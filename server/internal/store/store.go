// Package store applies changes sent by the phone and returns the changes it has not seen yet.
//
// Rules:
//   - Every record has an id chosen by the phone (UUID) and updated_at (epoch ms, the phone's clock).
//   - A change is applied only if it is newer than what the server has (last writer wins by updated_at).
//     Sending the same change twice therefore changes nothing.
//   - Every applied change gets the next number of change_seq. The phone keeps the largest number it
//     has received (the cursor) and next time asks only for changes after it.
//   - Deletions are records with deleted = true, so they reach other devices too.
package store

import (
	"context"
	"errors"
	"fmt"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"
)

// Session is one block of study time. Times are epoch milliseconds.
type Session struct {
	ID        string `json:"id"`
	StartedAt int64  `json:"startedAt"`
	EndedAt   int64  `json:"endedAt"`
	UpdatedAt int64  `json:"updatedAt"`
	Deleted   bool   `json:"deleted"`
}

// ProblemLog is a count of solved and correct questions.
type ProblemLog struct {
	ID         string  `json:"id"`
	SessionID  *string `json:"sessionId"`
	RecordedAt int64   `json:"recordedAt"`
	Solved     int     `json:"solved"`
	Correct    int     `json:"correct"`
	UpdatedAt  int64   `json:"updatedAt"`
	Deleted    bool    `json:"deleted"`
}

// Changes is what the phone sends and what the server returns.
type Changes struct {
	Sessions    []Session    `json:"sessions"`
	ProblemLogs []ProblemLog `json:"problemLogs"`
}

// ErrInvalid is returned (wrapped) when a sent record breaks a rule.
var ErrInvalid = errors.New("invalid record")

// Validate checks the records before touching the database.
func (c Changes) Validate() error {
	for _, s := range c.Sessions {
		if s.EndedAt < s.StartedAt {
			return fmt.Errorf("%w: session %s ends before it starts", ErrInvalid, s.ID)
		}
	}
	for _, l := range c.ProblemLogs {
		if l.Solved < 0 || l.Correct < 0 || l.Correct > l.Solved {
			return fmt.Errorf("%w: problem log %s has solved=%d correct=%d", ErrInvalid, l.ID, l.Solved, l.Correct)
		}
	}
	return nil
}

type Store struct {
	pool *pgxpool.Pool
}

func New(pool *pgxpool.Pool) *Store { return &Store{pool: pool} }

// syncLock serializes syncs so that sequence numbers are committed in order
// (otherwise a pull could pass a number whose row is committed later).
const syncLock = 7_100_001

// Sync applies [in] and returns the changes with a number greater than [since],
// together with the new cursor.
func (st *Store) Sync(ctx context.Context, since int64, in Changes) (Changes, int64, error) {
	if err := in.Validate(); err != nil {
		return Changes{}, 0, err
	}
	out := Changes{Sessions: []Session{}, ProblemLogs: []ProblemLog{}}
	var cursor int64
	err := pgx.BeginFunc(ctx, st.pool, func(tx pgx.Tx) error {
		if _, err := tx.Exec(ctx, `SELECT pg_advisory_xact_lock($1)`, syncLock); err != nil {
			return err
		}
		for _, s := range in.Sessions {
			_, err := tx.Exec(ctx, `
				INSERT INTO study_sessions (id, started_at, ended_at, updated_at, deleted, seq)
				VALUES ($1, $2, $3, $4, $5, nextval('change_seq'))
				ON CONFLICT (id) DO UPDATE SET
					started_at = EXCLUDED.started_at, ended_at = EXCLUDED.ended_at,
					updated_at = EXCLUDED.updated_at, deleted = EXCLUDED.deleted, seq = EXCLUDED.seq
				WHERE study_sessions.updated_at < EXCLUDED.updated_at`,
				s.ID, s.StartedAt, s.EndedAt, s.UpdatedAt, s.Deleted)
			if err != nil {
				return fmt.Errorf("upsert session %s: %w", s.ID, err)
			}
		}
		for _, l := range in.ProblemLogs {
			_, err := tx.Exec(ctx, `
				INSERT INTO problem_logs (id, session_id, recorded_at, solved, correct, updated_at, deleted, seq)
				VALUES ($1, $2, $3, $4, $5, $6, $7, nextval('change_seq'))
				ON CONFLICT (id) DO UPDATE SET
					session_id = EXCLUDED.session_id, recorded_at = EXCLUDED.recorded_at,
					solved = EXCLUDED.solved, correct = EXCLUDED.correct,
					updated_at = EXCLUDED.updated_at, deleted = EXCLUDED.deleted, seq = EXCLUDED.seq
				WHERE problem_logs.updated_at < EXCLUDED.updated_at`,
				l.ID, l.SessionID, l.RecordedAt, l.Solved, l.Correct, l.UpdatedAt, l.Deleted)
			if err != nil {
				return fmt.Errorf("upsert problem log %s: %w", l.ID, err)
			}
		}

		rows, err := tx.Query(ctx, `
			SELECT id::text, started_at, ended_at, updated_at, deleted
			FROM study_sessions WHERE seq > $1 ORDER BY seq`, since)
		if err != nil {
			return err
		}
		out.Sessions, err = pgx.CollectRows(rows, func(r pgx.CollectableRow) (Session, error) {
			var s Session
			err := r.Scan(&s.ID, &s.StartedAt, &s.EndedAt, &s.UpdatedAt, &s.Deleted)
			return s, err
		})
		if err != nil {
			return err
		}
		rows, err = tx.Query(ctx, `
			SELECT id::text, session_id::text, recorded_at, solved, correct, updated_at, deleted
			FROM problem_logs WHERE seq > $1 ORDER BY seq`, since)
		if err != nil {
			return err
		}
		out.ProblemLogs, err = pgx.CollectRows(rows, func(r pgx.CollectableRow) (ProblemLog, error) {
			var l ProblemLog
			err := r.Scan(&l.ID, &l.SessionID, &l.RecordedAt, &l.Solved, &l.Correct, &l.UpdatedAt, &l.Deleted)
			return l, err
		})
		if err != nil {
			return err
		}
		return tx.QueryRow(ctx, `
			SELECT GREATEST($1::bigint,
				COALESCE((SELECT max(seq) FROM study_sessions), 0),
				COALESCE((SELECT max(seq) FROM problem_logs), 0))`, since).Scan(&cursor)
	})
	if err != nil {
		return Changes{}, 0, err
	}
	return out, cursor, nil
}
