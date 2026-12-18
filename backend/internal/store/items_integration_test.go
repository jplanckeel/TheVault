package store

import (
	"context"
	"fmt"
	"os"
	"testing"
	"time"

	"github.com/jackc/pgx/v5/pgxpool"
	"github.com/jplanckeel/thevaultbo/internal/domain"
)

// Runs against a migrated database when TEST_DATABASE_URL is set.
func TestItemStore_LookupAndPricing_Postgres(t *testing.T) {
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
	items := NewItemStore(pool)
	prices := NewPriceStore(pool)
	// Unique ids: the tests can run again on the same database.
	run := fmt.Sprintf("%d", time.Now().UnixNano())

	quoted, err := items.Upsert(ctx, domain.Item{ExternalID: "lookup-quoted-" + run, Type: "game", Title: "Quoted", Platform: "GameCube", CoverURL: "https://img/q.jpg"})
	if err != nil {
		t.Fatal(err)
	}
	fresh, err := items.Upsert(ctx, domain.Item{ExternalID: "lookup-fresh-" + run, Type: "game", Title: "Fresh", Platform: "Wii"})
	if err != nil {
		t.Fatal(err)
	}
	if _, err := pool.Exec(ctx, `INSERT INTO item_aliases (external_id, item_id) VALUES ($2, $1)`, quoted.ID, "lookup-alias-"+run); err != nil {
		t.Fatal(err)
	}
	// Insert stamps NOW(): back-date the snapshot by hand.
	if _, err := pool.Exec(ctx, `INSERT INTO price_snapshots (item_id, source, condition, price_median, scraped_at) VALUES ($1, 'ebay_pal', 'cib', 10, NOW() - interval '2 days')`, quoted.ID); err != nil {
		t.Fatal(err)
	}
	recent := domain.PriceSnapshot{ItemID: fresh.ID, Source: "ebay_pal", Condition: "cib", PriceMedian: 10, ScrapedAt: time.Now()}
	if _, err := prices.Insert(ctx, recent); err != nil {
		t.Fatal(err)
	}

	entries, err := items.LookupByExternalIDs(ctx, []string{"lookup-alias-" + run, "lookup-fresh-" + run, "nope-" + run})
	if err != nil {
		t.Fatal(err)
	}
	if len(entries) != 2 || entries[0].ExternalID != "lookup-alias-"+run || entries[0].CoverURL != "https://img/q.jpg" {
		t.Fatalf("lookup = %+v", entries)
	}

	stale, err := items.ListForPricing(ctx, 24*time.Hour, 10)
	if err != nil {
		t.Fatal(err)
	}
	for _, it := range stale {
		if it.ID == fresh.ID {
			t.Errorf("an item quoted today is not stale")
		}
	}
	found := false
	for _, it := range stale {
		found = found || it.ID == quoted.ID
	}
	if !found {
		t.Errorf("an item quoted two days ago is stale")
	}

	// Tried today without a quote (no eBay listing): waits like a quoted item.
	tried, err := items.Upsert(ctx, domain.Item{ExternalID: "lookup-tried-" + run, Type: "game", Title: "Tried", Platform: "Game Boy"})
	if err != nil {
		t.Fatal(err)
	}
	if err := items.MarkEbayChecked(ctx, tried.ID); err != nil {
		t.Fatal(err)
	}
	// Tried two days ago, older than the quote of « quoted »: stays in the queue.
	if _, err := pool.Exec(ctx, `UPDATE items SET ebay_checked_at = NOW() - interval '3 days' WHERE id = $1`, quoted.ID); err != nil {
		t.Fatal(err)
	}
	stale, err = items.ListForPricing(ctx, 24*time.Hour, 1000)
	if err != nil {
		t.Fatal(err)
	}
	found = false
	for _, it := range stale {
		if it.ID == tried.ID {
			t.Errorf("an item tried today without listings is not stale")
		}
		found = found || it.ID == quoted.ID
	}
	if !found {
		t.Errorf("an older attempt does not hide a stale quote")
	}
}

// Covers survive app syncs and empty IGDB answers (TEST_DATABASE_URL).
func TestItemStore_CoverProtection_Postgres(t *testing.T) {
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
	items := NewItemStore(pool)
	run := fmt.Sprintf("%d", time.Now().UnixNano())

	console, err := items.Upsert(ctx, domain.Item{ExternalID: "cover-console-" + run, Type: "console", Title: "GameCube", Platform: "GameCube"})
	if err != nil {
		t.Fatal(err)
	}
	if err := items.UpdateIGDB(ctx, console.ID, domain.IGDBData{CoverURL: "https://img/logo.png"}); err != nil {
		t.Fatal(err)
	}
	// The app syncs the console again without a picture.
	again, err := items.Upsert(ctx, domain.Item{ExternalID: "cover-console-" + run, Type: "console", Title: "GameCube", Platform: "GameCube"})
	if err != nil || again.CoverURL != "https://img/logo.png" {
		t.Fatalf("cover after sync = %q, %v", again.CoverURL, err)
	}

	game, err := items.Upsert(ctx, domain.Item{ExternalID: "cover-game-" + run, Type: "game", Title: "Zelda", Platform: "GameCube"})
	if err != nil {
		t.Fatal(err)
	}
	if err := items.UpdateCoverURL(ctx, game.ID, "/covers/x.webp"); err != nil {
		t.Fatal(err)
	}
	if err := items.UpdateIGDB(ctx, game.ID, domain.IGDBData{IgdbID: "42", CoverURL: "https://img/igdb.jpg", Genres: "Action"}); err != nil {
		t.Fatal(err)
	}
	got, err := items.GetByID(ctx, game.ID)
	if err != nil || got.CoverURL != "/covers/x.webp" || got.Genres != "Action" || !got.AdminEdited {
		t.Fatalf("game = %+v, %v", got, err)
	}

	unknown, err := items.Upsert(ctx, domain.Item{ExternalID: "cover-unknown-" + run, Type: "game", Title: "Unknown", Platform: "Wii"})
	if err != nil {
		t.Fatal(err)
	}
	if err := items.MarkIGDBChecked(ctx, unknown.ID); err != nil {
		t.Fatal(err)
	}
	pending, err := items.ListWithoutIGDB(ctx)
	if err != nil {
		t.Fatal(err)
	}
	for _, it := range pending {
		if it.ID == unknown.ID {
			t.Errorf("an item checked today waits a week before the next IGDB attempt")
		}
	}
}
