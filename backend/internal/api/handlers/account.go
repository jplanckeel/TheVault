package handlers

import (
	"encoding/json"
	"errors"
	"log/slog"
	"net/http"

	"github.com/jplanckeel/thevaultbo/internal/store"
	"golang.org/x/crypto/bcrypt"
)

// DeleteAccount handles POST /api/v1/auth/delete-account {password}: erases the account of the
// caller. A wrong password is 403, not 401, which the app reads as an expired session.
//
// Admins are refused: the role is granted by e-mail (ADMIN_EMAILS), so erasing the account would
// let the next person signing up with that e-mail have it.
func (h *UserAuthHandler) DeleteAccount(w http.ResponseWriter, r *http.Request) {
	var body struct {
		Password string `json:"password"`
	}
	if err := json.NewDecoder(r.Body).Decode(&body); err != nil {
		http.Error(w, "invalid body", http.StatusBadRequest)
		return
	}
	userID, _ := r.Context().Value(UserIDKey).(string)
	user, err := h.users.GetByID(r.Context(), userID)
	if err != nil {
		http.Error(w, "unauthorized", http.StatusUnauthorized)
		return
	}
	if bcrypt.CompareHashAndPassword([]byte(user.PasswordHash), []byte(body.Password)) != nil {
		http.Error(w, "mot de passe incorrect", http.StatusForbidden)
		return
	}
	if user.IsAdmin {
		http.Error(w, "un compte administrateur ne peut pas être supprimé", http.StatusConflict)
		return
	}
	if err := h.users.Delete(r.Context(), user.ID); err != nil && !errors.Is(err, store.ErrNotFound) {
		slog.Error("delete account", "err", err)
		http.Error(w, "internal error", http.StatusInternalServerError)
		return
	}
	w.WriteHeader(http.StatusNoContent)
}
