FROM golang:1.27.4 AS go-base

FROM go-base AS dev-tools
# Same tools and versions as kc-seasonal / nightreign-relic.
RUN GOTOOLCHAIN=local go install golang.org/x/tools/cmd/goimports@v0.52.0
RUN GOTOOLCHAIN=local go install mvdan.cc/gofumpt@v0.12.0
RUN GOTOOLCHAIN=local go install honnef.co/go/tools/cmd/staticcheck@v0.8.2
RUN GOTOOLCHAIN=local go install golang.org/x/vuln/cmd/govulncheck@v1.9.0

# Development: docker compose run --rm app go test ./...
FROM go-base AS development
COPY --from=dev-tools /go/bin/ /go/bin/
WORKDIR /app
CMD ["go", "version"]

FROM go-base AS build
WORKDIR /src
COPY go.mod go.sum ./
RUN go mod download
COPY . .
RUN CGO_ENABLED=0 go build -trimpath -o /out/server ./cmd/server

# The server that keeps running on the home PC.
FROM gcr.io/distroless/static-debian12:nonroot AS runtime
COPY --from=build /out/server /server
EXPOSE 8080
ENTRYPOINT ["/server"]
