#!/bin/sh
# Go の開発用コマンド（コンテナで実行）。kc-seasonal の scripts/tools.sh と同じ形。
# WSL から Docker Desktop の docker.exe を使うときは DOCKER に入れる:
#   DOCKER="/mnt/c/Program Files/Docker/Docker/resources/bin/docker.exe" sh scripts/tools.sh test
set -eu
project_dir=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
cd "$project_dir"
DOCKER=${DOCKER:-docker}

usage() {
    cat <<'USAGE'
Usage: sh scripts/tools.sh <command>

  build       Build the images (development tools and the server)
  fmt         Rewrite Go files: goimports, then gofumpt
  fmt-check   Report formatting differences without changing files
  lint        Run go vet and Staticcheck
  vuln        Check known vulnerabilities with govulncheck
  test        Run go test (uses the studyscope_test database)
  check       fmt-check, lint and test
  tidy        go mod tidy
  up          Build and start the server and the database in the background
  logs        Follow the server's log
  down        Stop the server and the database (data is kept)
USAGE
}

run_tool() { "$DOCKER" compose run --rm -T app "$@"; }
run_nodb() { "$DOCKER" compose run --rm --no-deps -T app "$@"; }

fmt_check() {
    imports=$(run_nodb goimports -l cmd internal)
    formatting=$(run_nodb gofumpt -l cmd internal)
    [ -n "$imports" ] && printf 'goimports would change:\n%s\n' "$imports"
    [ -n "$formatting" ] && printf 'gofumpt would change:\n%s\n' "$formatting"
    [ -z "$imports$formatting" ] || exit 1
    printf 'Formatting is up to date.\n'
}

case "${1:-help}" in
    build) "$DOCKER" compose build ;;
    fmt) run_nodb goimports -w cmd internal; run_nodb gofumpt -w cmd internal ;;
    fmt-check) fmt_check ;;
    lint) run_nodb go vet ./...; run_nodb staticcheck ./... ;;
    vuln) run_nodb govulncheck ./... ;;
    test) run_tool go test ./... ;;
    check) fmt_check; run_nodb go vet ./...; run_nodb staticcheck ./...; run_tool go test ./... ;;
    tidy) run_nodb go mod tidy ;;
    up) "$DOCKER" compose up -d --build server ;;
    logs) "$DOCKER" compose logs -f server ;;
    down) "$DOCKER" compose down ;;
    *) usage ;;
esac
