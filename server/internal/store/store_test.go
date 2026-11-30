package store

import (
	"context"
	"errors"
	"os"
	"testing"

	"github.com/jackc/pgx/v5/pgxpool"

	"studyscope-server/internal/db"
)

// testStore needs a real PostgreSQL (DATABASE_URL). It empties the tables first.
func testStore(t *testing.T) *Store {
	t.Helper()
	if os.Getenv("DATABASE_URL") == "" {
		t.Skip("DATABASE_URL is not set")
	}
	ctx := context.Background()
	pool, err := db.Open(ctx)
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(pool.Close)
	if _, err := db.Migrate(ctx, pool); err != nil {
		t.Fatal(err)
	}
	if _, err := pool.Exec(ctx, `TRUNCATE study_sessions, problem_logs`); err != nil {
		t.Fatal(err)
	}
	return New(pool)
}

func count(t *testing.T, pool *pgxpool.Pool, table string) int {
	t.Helper()
	var n int
	if err := pool.QueryRow(context.Background(), `SELECT count(*) FROM `+table).Scan(&n); err != nil {
		t.Fatal(err)
	}
	return n
}

const (
	idA = "11111111-1111-4111-8111-111111111111"
	idB = "22222222-2222-4222-8222-222222222222"
	idL = "33333333-3333-4333-8333-333333333333"
)

func TestPushThenPull(t *testing.T) {
	st := testStore(t)
	ctx := context.Background()
	sid := idA
	in := Changes{
		Sessions:    []Session{{ID: idA, StartedAt: 1000, EndedAt: 61000, UpdatedAt: 5}},
		ProblemLogs: []ProblemLog{{ID: idL, SessionID: &sid, RecordedAt: 61000, Solved: 10, Correct: 7, UpdatedAt: 5}},
	}
	out, cursor, err := st.Sync(ctx, 0, in)
	if err != nil {
		t.Fatal(err)
	}
	if len(out.Sessions) != 1 || len(out.ProblemLogs) != 1 || cursor == 0 {
		t.Fatalf("got %d sessions, %d logs, cursor %d", len(out.Sessions), len(out.ProblemLogs), cursor)
	}
	if got := out.ProblemLogs[0]; got.SessionID == nil || *got.SessionID != idA || got.Correct != 7 {
		t.Fatalf("problem log came back as %+v", got)
	}

	// 同じ cursor で聞き直すと、新しい変更はない
	out, cursor2, err := st.Sync(ctx, cursor, Changes{})
	if err != nil {
		t.Fatal(err)
	}
	if len(out.Sessions)+len(out.ProblemLogs) != 0 || cursor2 != cursor {
		t.Fatalf("expected nothing new, got %+v cursor %d -> %d", out, cursor, cursor2)
	}
}

func TestSameChangeTwiceIsIdempotent(t *testing.T) {
	st := testStore(t)
	ctx := context.Background()
	in := Changes{Sessions: []Session{{ID: idA, StartedAt: 1, EndedAt: 2, UpdatedAt: 10}}}
	_, c1, err := st.Sync(ctx, 0, in)
	if err != nil {
		t.Fatal(err)
	}
	out, c2, err := st.Sync(ctx, c1, in)
	if err != nil {
		t.Fatal(err)
	}
	if c2 != c1 || len(out.Sessions) != 0 {
		t.Fatalf("resending changed something: cursor %d -> %d, %+v", c1, c2, out)
	}
	if n := count(t, st.pool, "study_sessions"); n != 1 {
		t.Fatalf("rows = %d", n)
	}
}

func TestNewerUpdateWinsOlderIsIgnored(t *testing.T) {
	st := testStore(t)
	ctx := context.Background()
	if _, _, err := st.Sync(ctx, 0, Changes{Sessions: []Session{{ID: idA, StartedAt: 1, EndedAt: 100, UpdatedAt: 20}}}); err != nil {
		t.Fatal(err)
	}
	// 古い変更（updated_at が小さい）は無視される
	if _, _, err := st.Sync(ctx, 0, Changes{Sessions: []Session{{ID: idA, StartedAt: 1, EndedAt: 999, UpdatedAt: 10}}}); err != nil {
		t.Fatal(err)
	}
	// 新しい削除は反映される
	out, _, err := st.Sync(ctx, 0, Changes{Sessions: []Session{{ID: idA, StartedAt: 1, EndedAt: 100, UpdatedAt: 30, Deleted: true}}})
	if err != nil {
		t.Fatal(err)
	}
	if len(out.Sessions) != 1 || out.Sessions[0].EndedAt != 100 || !out.Sessions[0].Deleted {
		t.Fatalf("got %+v", out.Sessions)
	}
}

func TestCursorReturnsOnlyLaterChanges(t *testing.T) {
	st := testStore(t)
	ctx := context.Background()
	_, c1, err := st.Sync(ctx, 0, Changes{Sessions: []Session{{ID: idA, StartedAt: 1, EndedAt: 2, UpdatedAt: 1}}})
	if err != nil {
		t.Fatal(err)
	}
	out, c2, err := st.Sync(ctx, c1, Changes{Sessions: []Session{{ID: idB, StartedAt: 3, EndedAt: 4, UpdatedAt: 1}}})
	if err != nil {
		t.Fatal(err)
	}
	if len(out.Sessions) != 1 || out.Sessions[0].ID != idB || c2 <= c1 {
		t.Fatalf("got %+v, cursor %d -> %d", out.Sessions, c1, c2)
	}
}

func TestInvalidRecordsAreRejected(t *testing.T) {
	st := testStore(t)
	ctx := context.Background()
	cases := []Changes{
		{Sessions: []Session{{ID: idA, StartedAt: 10, EndedAt: 5, UpdatedAt: 1}}},
		{ProblemLogs: []ProblemLog{{ID: idL, RecordedAt: 1, Solved: 3, Correct: 4, UpdatedAt: 1}}},
	}
	for _, c := range cases {
		if _, _, err := st.Sync(ctx, 0, c); !errors.Is(err, ErrInvalid) {
			t.Fatalf("expected ErrInvalid, got %v", err)
		}
	}
	if n := count(t, st.pool, "study_sessions") + count(t, st.pool, "problem_logs"); n != 0 {
		t.Fatalf("invalid records were stored: %d", n)
	}
}
