package handlers_test

import (
	"context"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"

	"github.com/jplanckeel/thevaultbo/internal/api/handlers"
	"github.com/jplanckeel/thevaultbo/internal/store"
	"golang.org/x/crypto/bcrypt"
)

func TestDeleteAccount(t *testing.T) {
	t.Setenv("JWT_SECRET", strings.Repeat("s", 32))
	hash, _ := bcrypt.GenerateFromPassword([]byte("motdepasse-solide"), bcrypt.MinCost)
	for name, tc := range map[string]struct {
		password string
		admin    bool
		want     int
		left     int
	}{
		"right password": {"motdepasse-solide", false, http.StatusNoContent, 0},
		"wrong password": {"faux", false, http.StatusForbidden, 1},
		"admin":          {"motdepasse-solide", true, http.StatusConflict, 1},
	} {
		t.Run(name, func(t *testing.T) {
			users := &memUsers{users: []store.User{{ID: "u1", Email: "a@example.com", PasswordHash: string(hash), IsAdmin: tc.admin}}}
			req := httptest.NewRequest(http.MethodPost, "/auth/delete-account", strings.NewReader(`{"password":"`+tc.password+`"}`))
			req = req.WithContext(context.WithValue(req.Context(), handlers.UserIDKey, "u1"))
			rec := httptest.NewRecorder()
			handlers.NewUserAuthHandler(users).DeleteAccount(rec, req)
			if rec.Code != tc.want || len(users.users) != tc.left {
				t.Errorf("status %d, %d accounts left; want %d, %d", rec.Code, len(users.users), tc.want, tc.left)
			}
		})
	}
}
