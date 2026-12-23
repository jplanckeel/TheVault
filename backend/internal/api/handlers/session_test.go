package handlers_test

import (
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
	"time"

	"github.com/golang-jwt/jwt/v5"
	"github.com/jplanckeel/thevaultbo/internal/api/handlers"
	"github.com/jplanckeel/thevaultbo/internal/store"
)

func TestRefresh(t *testing.T) {
	secret := strings.Repeat("s", 32)
	t.Setenv("JWT_SECRET", secret)
	now := time.Now()
	token := func(issued, expires time.Time) string {
		s, err := jwt.NewWithClaims(jwt.SigningMethodHS256, jwt.MapClaims{
			"sub": "u1", "iat": issued.Unix(), "exp": expires.Unix(),
		}).SignedString([]byte(secret))
		if err != nil {
			t.Fatal(err)
		}
		return s
	}
	valid := token(now.Add(-time.Hour), now.Add(time.Hour))
	for name, tc := range map[string]struct {
		token string
		reset time.Time
		want  int
	}{
		"valid":                {valid, time.Time{}, http.StatusOK},
		"reset before sign-in": {valid, now.Add(-2 * time.Hour), http.StatusOK},
		"reset after sign-in":  {valid, now.Add(-time.Minute), http.StatusUnauthorized},
		"expired":              {token(now.Add(-2*time.Hour), now.Add(-time.Hour)), time.Time{}, http.StatusUnauthorized},
		"none":                 {"", time.Time{}, http.StatusUnauthorized},
	} {
		t.Run(name, func(t *testing.T) {
			users := &memUsers{users: []store.User{{ID: "u1", Email: "collector@example.com"}}}
			h := handlers.NewUserAuthHandler(users).WithResets(&memResets{users: users, reset: tc.reset})
			req := httptest.NewRequest(http.MethodPost, "/auth/refresh", nil)
			req.Header.Set("Authorization", "Bearer "+tc.token)
			rec := httptest.NewRecorder()
			h.Refresh(rec, req)
			if rec.Code != tc.want {
				t.Errorf("status %d, want %d: %s", rec.Code, tc.want, rec.Body)
			}
		})
	}
}
