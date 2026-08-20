# CipherDrop

> Zero-knowledge file transfer that burns after reading.

Full design in [PROJECT.md](PROJECT.md). This README covers how to build and run
what exists today (**Phase 0 platform + Phases 1–6**: Metadata, Transfer,
zero-knowledge web client, gateway & security, event-driven Shredder, and the
Notification Service).

## Modules

| Module | Port | Purpose |
|---|---|---|
| `cipherdrop-shared` | – | DTOs, `FileState`, events (library) |
| `cipherdrop-config-server` | 8888 | Spring Cloud Config Server |
| `cipherdrop-discovery` | 8761 | Eureka service registry |
| `cipherdrop-gateway` | 8080 | Edge: routing, JWT auth on upload, rate limiting |
| `cipherdrop-metadata` | 8081 | Source of truth: lifecycle, atomic claim, envelope keys |
| `cipherdrop-transfer` | 8082 | Streaming upload/download + envelope encryption |
| `cipherdrop-shredder` | 8083 | Event-driven destruction: expiry, blob delete, sweep |
| `cipherdrop-notification` | 8084 | Consumes `file.downloaded` → emails the sender |

Public traffic should go through the **gateway on :8080**. The Metadata Service is
never exposed there — it is internal, called only service-to-service.

**Security model:** `POST /api/v1/upload` requires a valid JWT (only known senders
may upload); `GET /api/v1/download/**` is public (the capability is the key in the
link fragment, not a login). All `/api/v1/**` traffic is rate limited per IP via
Redis. For local dev the gateway mints a short-lived token at `POST /auth/dev-token`
(replace with a real identity provider in production).

## Prerequisites

- JDK 21+ (JDK 26 works; the build targets release 21). No local Maven needed —
  use the bundled wrapper (`./mvnw`, or `.\mvnw.cmd` on PowerShell).
- Docker (for MySQL et al.).

## Run it

**1. Start infrastructure**

```bash
docker compose up -d mysql minio redis rabbitmq mailpit
```

(`zipkin` is defined too but not needed until the observability phase. Mailpit is a
dev SMTP catcher — inspect captured notification emails at http://localhost:8025.)

**2. Build everything**

```bash
./mvnw clean install
```

**3. Start the services** (each in its own terminal)

```bash
./mvnw -pl cipherdrop-discovery spring-boot:run
```
```bash
./mvnw -pl cipherdrop-config-server spring-boot:run
```
```bash
./mvnw -pl cipherdrop-metadata spring-boot:run
```
```bash
./mvnw -pl cipherdrop-transfer spring-boot:run
```
```bash
./mvnw -pl cipherdrop-gateway spring-boot:run
```
```bash
./mvnw -pl cipherdrop-shredder spring-boot:run
```
```bash
./mvnw -pl cipherdrop-notification spring-boot:run
```

> After a download, the sender gets an email — view it in Mailpit at
> http://localhost:8025.
>
> Services boot even if discovery/config are down (config import is `optional:`).
> The gateway needs Redis; Metadata/Transfer/Shredder need RabbitMQ. For a quick
> transfer test without the edge you can skip the gateway and hit transfer on :8082.
>
> **Watch the 24h self-destruct without waiting a day:** start Metadata with a short
> TTL and upload a file you never download — the Shredder destroys it after the delay:
> ```bash
> ./mvnw -pl cipherdrop-metadata spring-boot:run -Dspring-boot.run.jvmArguments="-Dcipherdrop.ttl-millis=5000"
> ```

## Try it in the browser (zero-knowledge)

Open **http://localhost:8080/** (through the gateway) — pick a file, click
**Encrypt & upload**, and copy
the share link. Open the link (works once) to download and decrypt. The file is
encrypted in the browser with libsodium `secretstream`; the key lives only in the
URL fragment (`#…`) and is never sent to the server.

## Or hit the raw transfer API

```bash
# Upload any file (streamed, encrypted at rest) -> returns fileId + downloadPath
curl -X POST --data-binary @somefile.zip -H "Content-Type: application/octet-stream" \
  http://localhost:8082/api/v1/upload

# Download once -> streams the bytes back, then the file self-destructs
curl -o out.zip http://localhost:8082/api/v1/download/{id}

# Download again -> 409 Conflict (already downloaded, crypto-shredded)
```

> Note: the raw API stores whatever bytes you send. The **browser client** is what
> adds the client-side E2E encryption — with it, the server only ever sees ciphertext.

## Try the metadata API directly

```bash
# Create a file record -> returns fileId + envelopeKey + expiresAt
curl -s -X POST http://localhost:8081/api/v1/files -H "Content-Type: application/json" -d '{}'

# Claim it once (atomic) -> returns storagePath + envelopeKey
curl -s -X POST http://localhost:8081/api/v1/files/{id}/claim

# Claim again -> 409 Conflict (already claimed) -- proves one-time semantics

# Status (no key exposed)
curl -s http://localhost:8081/api/v1/files/{id}

# Crypto-shred (idempotent) -> 204
curl -s -X POST http://localhost:8081/api/v1/files/{id}/shred
```

## Observability (Phase 8)

All request-path services report to **Zipkin** (distributed tracing) and expose
**Prometheus** metrics:

- Traces: http://localhost:9411 — a single request is one trace across
  gateway → transfer → metadata (trace context also propagates over RabbitMQ to
  the async workers).
- Metrics: `GET http://localhost:<port>/actuator/prometheus` (HTTP timings, JVM,
  and Resilience4j circuit-breaker state).
- Logs carry `[service, traceId, spanId]` automatically for correlation.

## Notes

- **Resilience (Phase 7):** Transfer→Metadata calls are wrapped with Resilience4j
  (circuit breaker + retry) and bounded timeouts, so a Metadata outage yields a
  fast `503` instead of a hang. The worker queues dead-letter to
  `*.dlq` after retries, and consumers dedupe on event id (idempotent).
- **RabbitMQ on Docker Desktop (Windows):** the stock image can fail to boot with
  `Error when reading /var/lib/rabbitmq/.erlang.cookie: eacces` — Erlang rejects
  the cookie file's permissions on some Docker Desktop filesystems. If `rabbitmq`
  keeps exiting, remove its volume and recreate, or run a RabbitMQ you know boots
  on your machine on `localhost:5672` (guest/guest). This is environmental, not a
  CipherDrop issue.
- Schema is managed by **Flyway**; Hibernate is set to `validate`. If validation
  ever blocks startup during development, you can temporarily set
  `spring.jpa.hibernate.ddl-auto=none`.
- What's next (Phase 2): the **Transfer Service** — streaming upload/download +
  server-side envelope encryption — which calls this service's `create`/`claim`.
