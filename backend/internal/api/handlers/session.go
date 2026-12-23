package handlers

import (
	"errors"
	"net/http"
	"strings"

	"github.com/golang-jwt/jwt/v5"
	"github.com/jackc/pgx/v5"
)

// Refresh handles POST /api/v1/auth/refresh: swaps a valid session token for a fresh one, so
// the daily backup of the app keeps working without signing in every week. A token issued
// before the last password reset is refused: a stolen session cannot outlive the reset.
func (h *UserAuthHandler) Refresh(w http.ResponseWriter, r *http.Request) {
	if h.resets == nil {
		http.Error(w, "session refresh not configured", http.StatusNotImplemented)
		return
	}
	claims := jwt.MapClaims{}
	raw := strings.TrimPrefix(r.Header.Get("Authorization"), "Bearer ")
	_, err := jwt.ParseWithClaims(raw, claims, func(*jwt.Token) (any, error) { return h.secret, nil },
		jwt.WithValidMethods([]string{"HS256"}), jwt.WithExpirationRequired())
	issued, iatErr := claims.GetIssuedAt()
	userID, _ := claims.GetSubject()
	if err != nil || iatErr != nil || issued == nil || userID == "" {
		http.Error(w, "unauthorized", http.StatusUnauthorized)
		return
	}
	user, err := h.users.GetByID(r.Context(), userID)
	if errors.Is(err, pgx.ErrNoRows) {
		http.Error(w, "unauthorized", http.StatusUnauthorized)
		return
	}
	if err != nil {
		http.Error(w, "internal error", http.StatusInternalServerError)
		return
	}
	reset, err := h.resets.ResetSince(r.Context(), user.ID, issued.Time)
	if err != nil {
		http.Error(w, "internal error", http.StatusInternalServerError)
		return
	}
	if reset {
		http.Error(w, "unauthorized", http.StatusUnauthorized)
		return
	}
	token, err := h.signToken(user.ID)
	if err != nil {
		http.Error(w, "internal error", http.StatusInternalServerError)
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{"token": token, "user": userJSON(user)})
}
