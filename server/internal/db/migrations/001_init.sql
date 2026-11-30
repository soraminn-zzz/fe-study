-- 変更のたびに振る通し番号。端末は「前回もらった番号より後」の変更だけを受け取る。
CREATE SEQUENCE change_seq;

-- 時刻は端末と同じ epoch ミリ秒で持つ（updated_at の比較で後勝ちを決めるため、変換で丸めない）。
CREATE TABLE study_sessions (
    id         uuid PRIMARY KEY,
    started_at bigint  NOT NULL,
    ended_at   bigint  NOT NULL CHECK (ended_at >= started_at),
    updated_at bigint  NOT NULL,
    deleted    boolean NOT NULL DEFAULT false,
    seq        bigint  NOT NULL
);
CREATE INDEX study_sessions_seq ON study_sessions (seq);

CREATE TABLE problem_logs (
    id          uuid PRIMARY KEY,
    session_id  uuid,
    recorded_at bigint  NOT NULL,
    solved      integer NOT NULL CHECK (solved >= 0),
    correct     integer NOT NULL CHECK (correct >= 0 AND correct <= solved),
    updated_at  bigint  NOT NULL,
    deleted     boolean NOT NULL DEFAULT false,
    seq         bigint  NOT NULL
);
CREATE INDEX problem_logs_seq ON problem_logs (seq);
