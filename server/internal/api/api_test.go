package api

import (
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
)

const token = "0123456789abcdef0123456789abcdef"

// The store is nil: these requests must be answered before reaching it.
func TestHealthzNeedsNoToken(t *testing.T) {
	rec := httptest.NewRecorder()
	New(nil, token).ServeHTTP(rec, httptest.NewRequest(http.MethodGet, "/healthz", nil))
	if rec.Code != http.StatusOK {
		t.Fatalf("status %d", rec.Code)
	}
}

func TestSyncRejectsMissingOrWrongToken(t *testing.T) {
	for _, auth := range []string{"", "Bearer wrong", token} {
		req := httptest.NewRequest(http.MethodPost, "/v1/sync", strings.NewReader(`{"since":0}`))
		if auth != "" {
			req.Header.Set("Authorization", auth)
		}
		rec := httptest.NewRecorder()
		New(nil, token).ServeHTTP(rec, req)
		if rec.Code != http.StatusUnauthorized {
			t.Fatalf("auth %q: status %d", auth, rec.Code)
		}
	}
}

func TestSyncRejectsBadJSON(t *testing.T) {
	for _, body := range []string{`{`, `{"since":-1}`, `{"since":0,"unknown":1}`} {
		req := httptest.NewRequest(http.MethodPost, "/v1/sync", strings.NewReader(body))
		req.Header.Set("Authorization", "Bearer "+token)
		rec := httptest.NewRecorder()
		New(nil, token).ServeHTTP(rec, req)
		if rec.Code != http.StatusBadRequest {
			t.Fatalf("body %q: status %d", body, rec.Code)
		}
	}
}
