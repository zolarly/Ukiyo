FROM golang:1.26-alpine AS build
WORKDIR /src
COPY go.mod go.sum ./
RUN go mod download
COPY *.go ./
RUN CGO_ENABLED=0 go build -trimpath -ldflags="-s -w" -o /out/ukiyo .

FROM alpine:3.23
RUN mkdir -p /var/lib/ukiyo && chown 65532:65532 /var/lib/ukiyo && chmod 700 /var/lib/ukiyo
COPY --from=build /out/ukiyo /usr/local/bin/ukiyo
USER 65532:65532
ENTRYPOINT ["/usr/local/bin/ukiyo", "-config", "/etc/ukiyo/config.json"]
