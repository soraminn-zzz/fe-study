// Package api is the HTTP interface of the sync server.
package api

import (
	"crypto/subtle"
	"encoding/json"
	"errors"
	"log"
	"net/http"
	"strings"

	"studyscope-server/internal/store"
)

const maxBody = 5 << 20 // 5 MiB

// SyncRequest is the body of POST /v1/sync.
type SyncRequest struct {
	Since int64 `json:"since"`
	store.Changes
}

// SyncResponse is the answer of POST /v1/sync.
type SyncResponse struct {
	Cursor int64 `json:"cursor"`
	store.Changes
}

// New returns the server's routes. Every route except /healthz needs "Authorization: Bearer <token>".
func New(st *store.Store, token string) http.Handler {
	mux := http.NewServeMux()
	mux.HandleFunc("GET /healthz", func(w http.ResponseWriter, _ *http.Request) {
		w.Header().Set("Content-Type", "text/plain; charset=utf-8")
		_, _ = w.Write([]byte("ok\n"))
	})
	mux.Handle("POST /v1/sync", requireToken(token, http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		var req SyncRequest
		dec := json.NewDecoder(http.MaxBytesReader(w, r.Body, maxBody))
		dec.DisallowUnknownFields()
		if err := dec.Decode(&req); err != nil {
			http.Error(w, "bad request: "+err.Error(), http.StatusBadRequest)
			return
		}
		if req.Since < 0 {
			http.Error(w, "bad request: since must not be negative", http.StatusBadRequest)
			return
		}
		out, cursor, err := st.Sync(r.Context(), req.Since, req.Changes)
		if errors.Is(err, store.ErrInvalid) {
			http.Error(w, err.Error(), http.StatusBadRequest)
			return
		}
		if err != nil {
			log.Printf("sync: %v", err)
			http.Error(w, "internal error", http.StatusInternalServerError)
			return
		}
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(SyncResponse{Cursor: cursor, Changes: out})
	})))
	return mux
}

func requireToken(token string, next http.Handler) http.Handler {
	want := []byte("Bearer " + token)
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		got := []byte(strings.TrimSpace(r.Header.Get("Authorization")))
		if subtle.ConstantTimeCompare(got, want) != 1 {
			w.Header().Set("WWW-Authenticate", "Bearer")
			http.Error(w, "unauthorized", http.StatusUnauthorized)
			return
		}
		next.ServeHTTP(w, r)
	})
}
