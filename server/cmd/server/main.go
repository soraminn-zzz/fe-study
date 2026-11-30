// Command server is the sync server of StudyScope.
//
// Environment:
//
//	DATABASE_URL  PostgreSQL connection string
//	SYNC_TOKEN    the token the phone sends (Authorization: Bearer ...), at least 32 characters
//	ADDR          listen address (default ":8080")
package main

import (
	"context"
	"errors"
	"log"
	"net/http"
	"os"
	"os/signal"
	"syscall"
	"time"

	"studyscope-server/internal/api"
	"studyscope-server/internal/db"
	"studyscope-server/internal/store"
)

func main() {
	token := os.Getenv("SYNC_TOKEN")
	if len(token) < 32 {
		log.Fatal("SYNC_TOKEN must be set and at least 32 characters (see .env.example)")
	}
	addr := os.Getenv("ADDR")
	if addr == "" {
		addr = ":8080"
	}

	ctx, stop := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer stop()

	pool, err := db.Open(ctx)
	if err != nil {
		log.Fatal(err)
	}
	defer pool.Close()
	applied, err := db.Migrate(ctx, pool)
	if err != nil {
		log.Fatal(err)
	}
	for _, name := range applied {
		log.Printf("applied migration %s", name)
	}

	srv := &http.Server{
		Addr:              addr,
		Handler:           api.New(store.New(pool), token),
		ReadHeaderTimeout: 10 * time.Second,
		ReadTimeout:       30 * time.Second,
		WriteTimeout:      30 * time.Second,
	}
	go func() {
		<-ctx.Done()
		shutdown, cancel := context.WithTimeout(context.Background(), 10*time.Second)
		defer cancel()
		_ = srv.Shutdown(shutdown)
	}()
	log.Printf("listening on %s", addr)
	if err := srv.ListenAndServe(); err != nil && !errors.Is(err, http.ErrServerClosed) {
		log.Fatal(err)
	}
}
