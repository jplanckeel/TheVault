package handlers_test

import (
	"context"
	"fmt"
	"net/http"
	"net/http/httptest"
	"os"
	"strings"
	"testing"
	"time"

	"github.com/jackc/pgx/v5/pgxpool"
	"github.com/jplanckeel/thevaultbo/internal/api/handlers"
	"github.com/jplanckeel/thevaultbo/internal/store"
	"github.com/jplanckeel/thevaultbo/migrations"
)

// An e-mail belongs to one account, whatever its letter case. Needs TEST_DATABASE_URL.
func TestRegister_SameEmailOtherCase_Postgres(t *testing.T) {
	url := os.Getenv("TEST_DATABASE_URL")
	if url == "" {
		t.Skip("TEST_DATABASE_URL not set")
	}
	t.Setenv("JWT_SECRET", strings.Repeat("s", 32))
	if err := store.RunMigrations(migrations.FS, url); err != nil {
		t.Fatal(err)
	}
	pool, err := pgxpool.New(context.Background(), url)
	if err != nil {
		t.Fatal(err)
	}
	defer pool.Close()

	local := fmt.Sprintf("signup-%d", time.Now().UnixNano())
	h := handlers.NewUserAuthHandler(store.NewUserStore(pool))
	register := func(email string) *httptest.ResponseRecorder {
		rec := httptest.NewRecorder()
		body := fmt.Sprintf(`{"email":%q,"password":"motdepasse-solide","name":"T"}`, email)
		h.Register(rec, httptest.NewRequest(http.MethodPost, "/auth/register", strings.NewReader(body)))
		return rec
	}

	// An account created before e-mails were stored in lower case.
	if _, err := pool.Exec(context.Background(),
		`INSERT INTO users (email, password_hash) VALUES ($1, 'x')`, "Old-"+local+"@test.local"); err != nil {
		t.Fatal(err)
	}
	if rec := register("old-" + local + "@test.local"); rec.Code != http.StatusConflict {
		t.Errorf("older account with capitals: status %d, want 409", rec.Code)
	}
	if rec := register(local + "@test.local"); rec.Code != http.StatusCreated {
		t.Fatalf("first sign-up: %d %s", rec.Code, rec.Body)
	}
	if rec := register(strings.ToUpper(local) + "@test.local"); rec.Code != http.StatusConflict {
		t.Errorf("other case: status %d, want 409: %s", rec.Code, rec.Body)
	}
}
