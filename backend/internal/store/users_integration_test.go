package store

import (
	"context"
	"errors"
	"fmt"
	"os"
	"testing"
	"time"

	"github.com/jackc/pgx/v5/pgxpool"
)

// Runs against a migrated database when TEST_DATABASE_URL is set.
func TestDeleteUser_Postgres(t *testing.T) {
	url := os.Getenv("TEST_DATABASE_URL")
	if url == "" {
		t.Skip("TEST_DATABASE_URL not set")
	}
	ctx := context.Background()
	pool, err := pgxpool.New(ctx, url)
	if err != nil {
		t.Fatal(err)
	}
	defer pool.Close()
	s := NewUserStore(pool)
	u, err := s.Create(ctx, fmt.Sprintf("delete-%d@test.local", time.Now().UnixNano()), "x", "T")
	if err != nil {
		t.Fatal(err)
	}
	for _, q := range []string{
		`INSERT INTO user_backups (user_id, payload) VALUES ($1::uuid, '{}')`,
		`INSERT INTO user_backup_versions (user_id, payload, item_count) VALUES ($1::uuid, '{}', 0)`,
		`INSERT INTO shares (token, user_id, scope) VALUES ('t-' || $1::text, $1::text::uuid, 'collection')`,
		`INSERT INTO sync_events (source, action, actor) VALUES ('web', 'created', $1::text)`,
	} {
		if _, err := pool.Exec(ctx, q, u.ID); err != nil {
			t.Fatalf("%s: %v", q, err)
		}
	}
	if err := s.Delete(ctx, u.ID); err != nil {
		t.Fatal(err)
	}
	var left int
	if err := pool.QueryRow(ctx, `
		SELECT (SELECT count(*) FROM users WHERE id::text = $1)
		     + (SELECT count(*) FROM user_backups WHERE user_id::text = $1)
		     + (SELECT count(*) FROM user_backup_versions WHERE user_id::text = $1)
		     + (SELECT count(*) FROM shares WHERE user_id::text = $1)
		     + (SELECT count(*) FROM sync_events WHERE actor = $1)`, u.ID).Scan(&left); err != nil {
		t.Fatal(err)
	}
	if left != 0 {
		t.Errorf("%d rows still name the account", left)
	}
	if err := s.Delete(ctx, u.ID); !errors.Is(err, ErrNotFound) {
		t.Errorf("second delete: %v, want ErrNotFound", err)
	}
}
