# StudyScope 同期サーバー

スマホのアプリの記録を受け取って保存し、ほかの変更を返す API サーバー（Go、PostgreSQL）。自宅 PC の Docker Desktop で動かし、スマホからは Tailscale 経由でつなぐ。

## API

- `GET /healthz` … `ok`
- `POST /v1/sync`（`Authorization: Bearer <SYNC_TOKEN>`）
  - 送る: `{"since": <前回の cursor>, "sessions": [...], "problemLogs": [...]}`（端末の未送信の記録）
  - 返る: `{"cursor": <新しい cursor>, "sessions": [...], "problemLogs": [...]}`（`since` より後の変更）
  - 同じ id は `updatedAt` が新しいときだけ上書き（後勝ち）。同じものを何度送っても変わらない。削除は `deleted: true` の記録で伝える。

## 自宅 PC で動かす

1. `cp .env.example .env` して、`POSTGRES_PASSWORD` と `SYNC_TOKEN`（`openssl rand -hex 32`）を入れる。
2. `sh scripts/tools.sh up` … サーバーと DB を起動（`127.0.0.1:8090`）。Docker Desktop が起動すれば自動で再開する（`restart: unless-stopped`）。
3. Tailscale を PC とスマホに入れて、同じアカウントでログインする。管理画面（https://console.tailscale.com/admin/dns ）で MagicDNS と HTTPS 証明書を有効にする。
   - **注意**: HTTPS を有効にすると、PC の名前と tailnet の名前が証明書の公開記録（Certificate Transparency）に載る。PC の名前に本名などが入っていたら、先に Tailscale 上の名前を変える。
4. PC（Windows の PowerShell）で `tailscale serve --bg 8090` … `https://<PC名>.<tailnet名>.ts.net` が `127.0.0.1:8090` につながる（tailnet の中だけ。インターネットには出ない）。再起動後も続く。確認は `tailscale serve status`、やめるときは `tailscale serve reset`。
5. アプリの「設定」→「同期」に、その URL と `SYNC_TOKEN` を入れて「保存して同期」。

WSL から Docker Desktop を使うときは `DOCKER="/mnt/c/Program Files/Docker/Docker/resources/bin/docker.exe" sh scripts/tools.sh ...`。

## 開発

- `sh scripts/tools.sh check` … フォーマット確認、`go vet`、Staticcheck、テスト。テストは別のデータベース `studyscope_test` を使う。
- `sh scripts/tools.sh vuln` … govulncheck。
