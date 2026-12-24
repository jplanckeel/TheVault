package store

import (
	"context"
	"errors"
	"fmt"
	"os"
	"testing"
	"time"

	"github.com/jackc/pgx/v5/pgxpool"
	"github.com/jplanckeel/thevaultbo/internal/domain"
)

// The web collection shows the phone backup merged with the items added on the web.
func TestUserCollection_IncludesPhoneBackup(t *testing.T) {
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
	run := time.Now().UnixNano()
	var users [2]string
	for i := range users {
		if err := pool.QueryRow(ctx, `INSERT INTO users (email, password_hash, name) VALUES ($1, 'x', 'T') RETURNING id`,
			fmt.Sprintf("coll-%d-%d@test.local", run, i)).Scan(&users[i]); err != nil {
			t.Fatal(err)
		}
	}
	items, collections := NewItemStore(pool), NewUserCollectionStore(pool)
	ids := map[string]string{}
	for _, name := range []string{"owned", "loaned", "wished", "sold", "web", "merged", "target"} {
		it, err := items.Upsert(ctx, domain.Item{ExternalID: fmt.Sprintf("%s-%d", name, run), Type: "game", Title: name})
		if err != nil {
			t.Fatal(err)
		}
		ids[name] = it.ID
	}
	if _, err := items.Merge(ctx, ids["merged"], ids["target"]); err != nil {
		t.Fatal(err)
	}
	payload := fmt.Sprintf(`{"items":[
		{"id":"owned-%[1]d","status":"OWNED"},{"id":"loaned-%[1]d","status":"LOANED"},
		{"id":"wished-%[1]d","status":"WISHLIST"},{"id":"sold-%[1]d","status":"SOLD"},
		{"id":"merged-%[1]d","status":"OWNED"},{"id":"target-%[1]d","status":"WISHLIST"},
		{"id":"unknown-%[1]d","status":"OWNED"}]}`, run)
	if _, err := NewVaultStore(pool).SaveBackup(ctx, users[0], []byte(payload), 7); err != nil {
		t.Fatal(err)
	}
	for _, name := range []string{"web", "owned"} { // "owned" is on both sides: listed once
		if err := collections.Add(ctx, users[0], ids[name], "owned"); err != nil {
			t.Fatal(err)
		}
	}

	check := func(user, status string, want ...string) {
		t.Helper()
		list, err := collections.ListByUser(ctx, user, status)
		if err != nil {
			t.Fatal(err)
		}
		got := map[string]bool{}
		for _, it := range list {
			got[it.Title] = true
		}
		if len(list) != len(want) {
			t.Fatalf("%s = %v, want %v", status, got, want)
		}
		for _, w := range want {
			if !got[w] {
				t.Fatalf("%s = %v, want %v", status, got, want)
			}
		}
	}
	check(users[0], "owned", "owned", "loaned", "target", "web")
	check(users[0], "wishlist", "wished")
	check(users[1], "owned")

	counts, err := items.OwnerCounts(ctx)
	if err != nil || counts[ids["owned"]] != 1 || counts[ids["loaned"]] != 1 || counts[ids["sold"]] != 0 {
		t.Fatalf("owner counts: %v", err)
	}
	for _, name := range []string{"owned", "target"} {
		if err := collections.Remove(ctx, users[0], ids[name]); !errors.Is(err, ErrInBackup) {
			t.Fatalf("remove %s: %v", name, err)
		}
	}
	if err := collections.Remove(ctx, users[0], ids["web"]); err != nil {
		t.Fatal(err)
	}
	check(users[0], "owned", "owned", "loaned", "target")
}
