# CipherDrop

> Zero-knowledge file transfer that burns after reading.

A self-hosted web service for sending files of virtually unlimited size to a
recipient, with three hard guarantees:

1. **Constant memory** — arbitrarily large files stream through the server
   without ever being held in memory, so the server never OOMs.
2. **Zero-knowledge** — the file is end-to-end encrypted in the browser; the
   server infrastructure can never read its contents.
3. **Guaranteed destruction** — the file is permanently destroyed the moment it
   is downloaded, or after 24 hours, whichever comes first.

---

## 1. The problem it solves

Sending a sensitive file to someone is surprisingly hard to do *safely*:

- Email attachments sit on mail servers forever and have size limits.
- Cloud drives (Drive, Dropbox) can read your files, keep copies, and links
  live indefinitely.
- Most "file transfer" tools trust the server with your plaintext.

CipherDrop is a self-hosted alternative where **the operator of the server
cannot read your files**, the file **cannot be downloaded twice**, and it
**deletes itself** — while still handling huge files on modest hardware.

Think: self-hosted Firefox Send / WeTransfer, but end-to-end encrypted and
strictly burn-after-reading.

---

## 2. The three guarantees, and how each is achieved

### 2.1 Constant memory (unlimited file size)

The file is never buffered whole, on upload or download. It flows as a stream
of small chunks (e.g. a few MB), and the server writes/reads one chunk at a
time. Peak server memory is ~one chunk, independent of file size.

- **Upload:** client streams encrypted chunks → server pipes them straight to
  blob storage.
- **Download:** server streams chunks from blob storage → client.
- Implemented with **Java 21 virtual threads + `InputStream`** *or* **Spring
  WebFlux `Flux<DataBuffer>`** for end-to-end backpressure.

### 2.2 Zero-knowledge (server can't read the file)

All content encryption happens **client-side, in the browser**:

- The browser generates a random **secret key** and encrypts the file in chunks
  using a streaming AEAD (**libsodium `secretstream`**, XChaCha20-Poly1305).
- The key is placed in the **URL fragment** (`.../download/{id}#{key}`). The
  fragment after `#` is **never sent to the server** by the browser, so the
  server only ever sees ciphertext.
- Filename and metadata are encrypted too, not just the bytes.

The server additionally wraps stored ciphertext in a **server-side envelope
key** (see below) — but that key protects storage, not content; the content is
already unreadable without the client key.

### 2.3 Guaranteed destruction (crypto-shredding)

Physically erasing bytes from modern storage (SSD wear-leveling, backups,
replicas, OS caches) **cannot be guaranteed**. So instead of scrubbing bytes,
CipherDrop uses **crypto-shredding**:

- Stored ciphertext is encrypted at rest under a per-file **envelope key**
  (`AES/GCM`, held by the Metadata Service).
- To "destroy" a file, we **delete the envelope key**. Without it, the leftover
  bytes are computationally unrecoverable.
- We reduce the intractable problem ("reliably erase N GB") to the tractable one
  ("delete a 32-byte key").

This is a **computational** guarantee (as strong as AES/ChaCha), **not** a
physical-erasure guarantee — and the README states this honestly.

Two separate concerns, done in order:

1. **Key shred** = security. Instant, atomic, authoritative.
2. **Blob delete** = housekeeping / space reclamation. Async, retryable,
   best-effort — safe to lag because the key is already gone.

Destruction triggers:

- **On download** — an atomic one-time claim; then shred + blob delete.
- **On 24h TTL** — a delayed RabbitMQ message fires; shred + blob delete.
- **Safety net** — a periodic reconciliation sweeper deletes orphan blobs.

---

## 3. Who does what (the two users)

This is **store-and-forward**, not peer-to-peer. Sender and recipient are almost
never online at the same time.

- **Sender (A):** picks a file → browser encrypts it → uploads ciphertext →
  gets a link `.../download/{id}#{key}` → shares the link out-of-band
  (WhatsApp/email). The encrypted file waits on the server.
- **Recipient (B):** clicks the link → browser downloads ciphertext, reads the
  key from the `#` fragment, decrypts locally. The moment the download is
  claimed, the file is destroyed.

---

## 4. Architecture (microservices)

```
                         ┌──────────────────────┐
   Browser (JS crypto) ──▶  Spring Cloud Gateway │  auth, routing, rate limit
                         └──────────┬───────────┘
                       ┌────────────┴────────────┐
                       ▼                         ▼
            ┌────────────────────┐    ┌────────────────────┐
            │  Transfer Service  │───▶│  Metadata Service  │  source of truth
            │  streaming up/down │REST│  state machine,    │
            │  envelope crypto   │◀───│  atomic claim, keys│
            └─────────┬──────────┘    │  + PostgreSQL      │
                      │               └─────────┬──────────┘
                      ▼                         │ publishes events
                 Blob (MinIO)                   ▼
                      ▲                   ┌──────────────┐
                      │                   │   RabbitMQ   │
                      │            ┌──────┴──────┬───────┘
                      │            ▼             ▼
                      │     ┌────────────┐ ┌──────────────┐
                      └─────│  Shredder  │ │ Notification │
                       blob │  Service   │ │   Service    │
                       del  │ shred+TTL  │ │ email/webhook│
                            └────────────┘ └──────────────┘

Cross-cutting: Config Server + Service Discovery + Zipkin tracing
```

### Communication rules

- **Synchronous (REST):** Transfer → Metadata (create record, claim, fetch key).
  Single source of truth for file state.
- **Asynchronous (RabbitMQ):** Metadata → Shredder / Notification (events,
  delayed TTL). Fire-and-forget side effects. **File bytes never go through the
  broker** — only small event messages.

### Services

| Service | Responsibility |
|---|---|
| **Gateway** | Edge: routing, JWT auth, rate limiting, TLS, CORS |
| **Metadata Service** | Source of truth: `files` table, state machine, atomic one-time claim, envelope-key lifecycle, event publishing |
| **Transfer Service** | Streaming upload/download, server-side envelope encryption, blob I/O to MinIO |
| **Shredder Service** | RabbitMQ consumer: crypto-shred, blob deletion, delayed 24h TTL, reconciliation sweeper |
| **Notification Service** | RabbitMQ consumer: emails/webhooks the sender on download |

---

## 5. File lifecycle (state machine)

```
   AVAILABLE ──(B claims)──▶ CLAIMED ──(stream done)──▶ DESTROYED
       │
       └──(24h delayed msg fires)──▶ EXPIRED
```

Once a file leaves `AVAILABLE`, it can never be downloaded again. The transition
out of `AVAILABLE` is **atomic** (optimistic locking / conditional UPDATE), so
concurrent/duplicate downloads can't both succeed — exactly one wins, the rest
get 404.

---

## 6. Tech stack

| Layer | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 3 |
| Streaming | Virtual threads + `InputStream` (or Spring WebFlux) |
| Browser crypto | libsodium.js (`secretstream`) — client-side, unavoidable for E2E |
| Server envelope crypto | JCA `AES/GCM` (or Google Tink) |
| Metadata DB | PostgreSQL + Spring Data JPA (optimistic locking via `@Version`) |
| Messaging | RabbitMQ + Spring AMQP (delayed-message plugin) |
| Blob storage | MinIO (S3-compatible); local disk in dev |
| Gateway / auth | Spring Cloud Gateway + Spring Security (JWT) |
| Config / discovery | Spring Cloud Config + Eureka/Consul |
| Resilience | Resilience4j (circuit breakers, retries, DLQ) |
| Observability | Micrometer + Zipkin, structured logs, Prometheus/Grafana |
| Build | Maven (multi-module) |
| Packaging | Docker Compose (dev), Kubernetes (optional, prod) |
| Testing | JUnit + Testcontainers (Postgres, RabbitMQ, MinIO) |

---

## 7. Key concepts (glossary)

- **End-to-end encryption (E2E) / zero-knowledge** — encrypted on client,
  decrypted on client; server never sees plaintext or key.
- **AEAD / `secretstream`** — authenticated, chunked, streaming encryption.
- **Nonce** — number-used-once paired with the key per encryption.
- **URL fragment (`#`)** — the part of a URL browsers never send to the server;
  carries the decryption key.
- **Streaming / chunking / backpressure** — process data in small pieces, with
  the consumer able to signal "slow down" to bound memory.
- **Envelope encryption** — encrypt data with a key, then guard that key;
  enables crypto-shredding.
- **Crypto-shredding** — "delete" data by deleting its key.
- **TTL** — time-to-live (24h auto-expiry).
- **Atomic claim / optimistic locking / compare-and-swap** — guarantee a
  one-time download under concurrency.
- **State machine** — modeled file lifecycle with defined transitions.
- **Event-driven / delayed message / DLQ** — async side effects via RabbitMQ.

---

## 8. Security model & honest caveats

Stated plainly (these strengthen the project, not weaken it):

- **Crypto-shred is computational, not physical.** Data is unrecoverable without
  the key, but we do not guarantee bytes are scrubbed from all media.
- **Served-JS trust boundary.** Because the crypto runs in browser JS served by
  the server, a malicious operator could serve tampered code that leaks the key.
  This is the fundamental limitation of all browser-based E2E crypto. Mitigate
  with Subresource Integrity / signed releases; it cannot be fully closed in a
  pure web app.
- **Metadata leakage.** The server still sees file size, timing, and IPs.
  Mitigate size leakage by padding to buckets.

---

## 9. Build roadmap (microservices-first, one service at a time)

```
0  Platform          config server, discovery, docker-compose infra
1  Metadata Service  source of truth — build FIRST
2  Transfer Service  streaming + envelope crypto (depends on Metadata)
3  Frontend crypto   client-side E2E, URL-fragment key (zero-knowledge)
4  Gateway + Security edge routing, JWT, rate limiting
5  Shredder Service  RabbitMQ + destruction (shred, TTL, sweeper)
6  Notification Svc  async email/webhook side effects
7  Resilience        Resilience4j, DLQ, idempotency
8  Observability     distributed tracing, metrics
9  Hardening         K8s, contract tests, padding, README
```

**Why this order:** Metadata is the source of truth — every other service either
calls it or reacts to its events, so it comes first. Transfer needs Metadata.
The gateway needs services to route to. The workers need events to consume.
Resilience/observability/hardening are cross-cutting and come last.

---

## 10. Module layout (Maven multi-module)

```
cipherdrop/
├── pom.xml                      (parent / aggregator)
├── cipherdrop-shared/           DTOs, event schemas, common config
├── cipherdrop-metadata/         Metadata Service
├── cipherdrop-transfer/         Transfer Service
├── cipherdrop-gateway/          API Gateway
├── cipherdrop-shredder/         Shredder Service
├── cipherdrop-notification/     Notification Service
├── frontend/                    static HTML + JS crypto client
└── docker-compose.yml           Postgres, RabbitMQ, MinIO, Zipkin
```
