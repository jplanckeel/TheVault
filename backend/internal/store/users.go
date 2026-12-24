package store

import (
	"context"
	"errors"
	"fmt"
	"time"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgconn"
	"github.com/jackc/pgx/v5/pgxpool"
)

// ErrEmailTaken is returned when an account already uses the e-mail, whatever its letter case.
var ErrEmailTaken = errors.New("email already registered")

// uniqueViolation is the Postgres error code of a broken UNIQUE constraint.
const uniqueViolation = "23505"

// User represents a registered user.
type User struct {
	ID           string    `json:"id"`
	Email        string    `json:"email"`
	PasswordHash string    `json:"-"`
	Name         string    `json:"name"`
	IsAdmin      bool      `json:"is_admin"`
	CreatedAt    time.Time `json:"created_at"`
}

// UserStore defines persistence operations for users.
type UserStore interface {
	// Create adds an account. Returns ErrEmailTaken when the e-mail is used, in any letter case.
	Create(ctx context.Context, email, passwordHash, name string) (User, error)
	GetByEmail(ctx context.Context, email string) (User, error)
	GetByID(ctx context.Context, id string) (User, error)
	// PromoteAdmins grants the admin role to the given e-mails (bootstrap from ADMIN_EMAILS).
	PromoteAdmins(ctx context.Context, emails []string) (int64, error)
	// Delete erases the account with its backups, share links and collection, and its
	// identity in the audit logs. ErrNotFound when there is no such account.
	Delete(ctx context.Context, id string) error
}

// PostgresUserStore implements UserStore.
type PostgresUserStore struct {
	pool *pgxpool.Pool
}

func NewUserStore(pool *pgxpool.Pool) *PostgresUserStore {
	return &PostgresUserStore{pool: pool}
}

// Create stores the e-mail in lower case, so the UNIQUE constraint also stops two concurrent
// sign-ups. The NOT EXISTS check covers older accounts stored with capitals.
func (s *PostgresUserStore) Create(ctx context.Context, email, passwordHash, name string) (User, error) {
	var u User
	err := s.pool.QueryRow(ctx,
		`INSERT INTO users (email, password_hash, name)
		 SELECT lower($1::text), $2::text, $3::text
		 WHERE NOT EXISTS (SELECT 1 FROM users WHERE lower(email) = lower($1::text))
		 RETURNING id, email, password_hash, name, is_admin, created_at`,
		email, passwordHash, name,
	).Scan(&u.ID, &u.Email, &u.PasswordHash, &u.Name, &u.IsAdmin, &u.CreatedAt)
	var pgErr *pgconn.PgError
	if errors.Is(err, pgx.ErrNoRows) || (errors.As(err, &pgErr) && pgErr.Code == uniqueViolation) {
		return User{}, ErrEmailTaken
	}
	return u, err
}

func (s *PostgresUserStore) GetByEmail(ctx context.Context, email string) (User, error) {
	var u User
	err := s.pool.QueryRow(ctx,
		`SELECT id, email, password_hash, name, is_admin, created_at FROM users WHERE lower(email) = lower($1)`, email,
	).Scan(&u.ID, &u.Email, &u.PasswordHash, &u.Name, &u.IsAdmin, &u.CreatedAt)
	return u, err
}

func (s *PostgresUserStore) GetByID(ctx context.Context, id string) (User, error) {
	var u User
	err := s.pool.QueryRow(ctx,
		`SELECT id, email, password_hash, name, is_admin, created_at FROM users WHERE id = $1`, id,
	).Scan(&u.ID, &u.Email, &u.PasswordHash, &u.Name, &u.IsAdmin, &u.CreatedAt)
	return u, err
}

// PromoteAdmins sets is_admin for the given e-mails (case-insensitive) and returns the number of users promoted.
func (s *PostgresUserStore) PromoteAdmins(ctx context.Context, emails []string) (int64, error) {
	if len(emails) == 0 {
		return 0, nil
	}
	tag, err := s.pool.Exec(ctx,
		`UPDATE users SET is_admin = TRUE WHERE NOT is_admin AND lower(email) = ANY($1)`, emails)
	if err != nil {
		return 0, err
	}
	return tag.RowsAffected(), nil
}

// deletedActor replaces the user ID or e-mail of an erased account in the audit logs.
const deletedActor = "deleted-account"

// Delete relies on ON DELETE CASCADE for the tables that reference users; the audit logs keep
// a plain ID or e-mail, which is anonymised.
func (s *PostgresUserStore) Delete(ctx context.Context, id string) error {
	tx, err := s.pool.Begin(ctx)
	if err != nil {
		return fmt.Errorf("begin: %w", err)
	}
	defer func() { _ = tx.Rollback(ctx) }()

	var email string
	err = tx.QueryRow(ctx, `DELETE FROM users WHERE id = $1 RETURNING email`, id).Scan(&email)
	if errors.Is(err, pgx.ErrNoRows) {
		return ErrNotFound
	}
	if err != nil {
		return fmt.Errorf("delete user: %w", err)
	}
	for _, q := range []string{
		`UPDATE sync_events SET actor = $3 WHERE actor IN ($1, $2)`,
		`UPDATE scrape_jobs SET triggered_by = $3 WHERE triggered_by IN ($1, $2)`,
		`UPDATE item_tombstones SET deleted_by = $3 WHERE deleted_by IN ($1, $2)`,
	} {
		if _, err := tx.Exec(ctx, q, id, email, deletedActor); err != nil {
			return fmt.Errorf("anonymise logs: %w", err)
		}
	}
	if err := tx.Commit(ctx); err != nil {
		return fmt.Errorf("commit: %w", err)
	}
	return nil
}
