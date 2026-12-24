package store

import (
	"context"
	"errors"
	"fmt"
	"time"

	"github.com/jackc/pgx/v5/pgxpool"
	"github.com/jplanckeel/thevaultbo/internal/domain"
)

// ErrInBackup is returned when removing an item that the user's phone backup still holds:
// the app is the reference for it, so it would come back at once.
var ErrInBackup = errors.New("item is managed by the mobile app")

// userVaultItems lists what each user owns or wants: the items added on the web plus those
// of the current phone backup, whose ids are the external ids of the catalogue. An item
// owned on one side is owned. added_at is NULL for the items of the backup.
const userVaultItems = `
	SELECT DISTINCT ON (v.user_id, v.item_id) v.user_id, v.item_id, v.status, v.added_at
	FROM (
		SELECT user_id, item_id, status, added_at FROM user_collections
		UNION ALL
		SELECT b.user_id, ids.item_id,
		       CASE WHEN e.item ->> 'status' = 'WISHLIST' THEN 'wishlist' ELSE 'owned' END,
		       NULL::timestamptz
		FROM user_backups b
		CROSS JOIN LATERAL jsonb_array_elements(b.payload -> 'items') AS e(item)
		JOIN (
			SELECT external_id, id AS item_id FROM items
			UNION ALL
			SELECT external_id, item_id FROM item_aliases
		) ids ON ids.external_id = e.item ->> 'id'
		WHERE e.item ->> 'status' IN ('OWNED', 'LOANED', 'WISHLIST')
	) v
	ORDER BY v.user_id, v.item_id, (v.status = 'owned') DESC, v.added_at NULLS LAST
`

// UserCollectionEntry represents an item in a user's collection.
type UserCollectionEntry struct {
	UserID  string    `json:"user_id"`
	ItemID  string    `json:"item_id"`
	Status  string    `json:"status"` // "owned" or "wishlist"
	AddedAt time.Time `json:"added_at"`
}

// UserCollectionStore defines persistence for user collections.
type UserCollectionStore interface {
	Add(ctx context.Context, userID, itemID, status string) error
	// Remove deletes an item added on the web, ErrInBackup when the phone backup holds it.
	Remove(ctx context.Context, userID, itemID string) error
	// ListByUser merges the web collection and the phone backup, latest additions first.
	ListByUser(ctx context.Context, userID, status string) ([]domain.Item, error)
}

// PostgresUserCollectionStore implements UserCollectionStore.
type PostgresUserCollectionStore struct {
	pool *pgxpool.Pool
}

func NewUserCollectionStore(pool *pgxpool.Pool) *PostgresUserCollectionStore {
	return &PostgresUserCollectionStore{pool: pool}
}

func (s *PostgresUserCollectionStore) Add(ctx context.Context, userID, itemID, status string) error {
	_, err := s.pool.Exec(ctx,
		`INSERT INTO user_collections (user_id, item_id, status) VALUES ($1, $2, $3)
		 ON CONFLICT (user_id, item_id) DO UPDATE SET status = $3`,
		userID, itemID, status,
	)
	return err
}

func (s *PostgresUserCollectionStore) Remove(ctx context.Context, userID, itemID string) error {
	var inBackup bool
	if err := s.pool.QueryRow(ctx, `
		SELECT EXISTS (
			SELECT 1 FROM user_backups b
			CROSS JOIN LATERAL jsonb_array_elements(b.payload -> 'items') AS e(item)
			WHERE b.user_id = $1
			  AND e.item ->> 'status' IN ('OWNED', 'LOANED', 'WISHLIST')
			  AND e.item ->> 'id' IN (
				SELECT external_id FROM items WHERE id = $2
				UNION ALL
				SELECT external_id FROM item_aliases WHERE item_id = $2))`,
		userID, itemID,
	).Scan(&inBackup); err != nil {
		return fmt.Errorf("collection remove: %w", err)
	}
	if inBackup {
		return ErrInBackup
	}
	_, err := s.pool.Exec(ctx,
		`DELETE FROM user_collections WHERE user_id = $1 AND item_id = $2`,
		userID, itemID,
	)
	return err
}

func (s *PostgresUserCollectionStore) ListByUser(ctx context.Context, userID, status string) ([]domain.Item, error) {
	rows, err := s.pool.Query(ctx,
		`SELECT `+prefixedItemCols("i")+`
		 FROM (`+userVaultItems+`) uc
		 JOIN items i ON i.id = uc.item_id
		 WHERE uc.user_id = $1 AND uc.status = $2
		 ORDER BY COALESCE(uc.added_at, i.created_at) DESC, i.title`,
		userID, status,
	)
	if err != nil {
		return nil, err
	}
	defer rows.Close()

	var items []domain.Item
	for rows.Next() {
		var item domain.Item
		if err := scanItem(rows, &item); err != nil {
			return nil, err
		}
		items = append(items, item)
	}
	if items == nil {
		items = []domain.Item{}
	}
	return items, rows.Err()
}
