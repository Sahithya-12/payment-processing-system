# Payment Processing System (Event-Driven Microservices)

A small but realistic payment-processing backend built with **Java, Spring Boot, Apache Kafka, and MySQL**,
demonstrating patterns used in real payment platforms: **idempotent transaction creation, asynchronous
fraud checking, and event-driven service-to-service communication.**

## Why this project exists

Most CRUD demo projects don't show how payment systems actually behave under real constraints:
- A client might retry the same request — the system must not double-process it.
- Fraud/risk checks shouldn't block the API response — they happen asynchronously.
- Services shouldn't share a database — they communicate through events.

This project implements all three with the smallest possible set of moving parts.

## Architecture

```mermaid
sequenceDiagram
    participant Client
    participant TS as transaction-service
    participant DB as MySQL
    participant Kafka
    participant FC as fraud-check-service
    participant NS as notification-service

    Client->>TS: POST /api/v1/transactions
    TS->>DB: Save transaction (status = PENDING)
    TS-->>Client: 201 Created (PENDING)
    TS->>Kafka: publish transactions.created

    Kafka->>FC: consume transactions.created
    FC->>FC: Evaluate rules (amount threshold, velocity check)
    FC->>Kafka: publish transactions.processed

    Kafka->>NS: consume transactions.processed
    NS->>TS: PUT /internal/v1/transactions/{ref}/status
    TS->>DB: Update status (APPROVED / DECLINED)
    NS->>NS: Log simulated notification

    Client->>TS: GET /api/v1/transactions/{ref}
    TS-->>Client: 200 OK (APPROVED / DECLINED)
```

**Why three services instead of one?** This mirrors how payment platforms actually separate concerns:
transaction intake, risk/fraud evaluation, and downstream notification/settlement typically have very
different scaling needs, release cadences, and ownership teams. Kafka decouples them so a slow or failing
fraud-check deployment never blocks transaction intake.

## Services

| Service | Port | Responsibility |
|---|---|---|
| `transaction-service` | 8081 | Accepts payment requests, enforces idempotency, persists transactions, publishes `transactions.created`, exposes an internal endpoint to finalize status |
| `fraud-check-service` | 8082 | Consumes `transactions.created`, applies fraud rules, publishes `transactions.processed` |
| `notification-service` | 8083 | Consumes `transactions.processed`, calls back to `transaction-service` to finalize status, logs a simulated user notification |

## Key design decisions (good interview talking points)

**1. Idempotency**
The client supplies a `transactionRef` (e.g. a UUID it generates itself). `transaction-service` checks for
an existing record before inserting, and a **database-level unique constraint** on `transactionRef` is the
real safety net if two identical requests race each other. Retrying a request with the same ref is always
safe — it never double-charges.

**2. Asynchronous fraud checking via Kafka**
`transaction-service` doesn't wait for a fraud verdict before responding to the client — it publishes an
event and returns `201 Created` with status `PENDING`. `fraud-check-service` processes independently, so a
slow rule engine (or a spike in traffic) never adds latency to the API response.

**3. Two simple fraud rules, not a black box**
- **Amount threshold**: flags/declines any single transaction above a configured limit.
- **Velocity check**: flags a sender making too many transactions within a rolling time window
  (in-memory `ConcurrentHashMap` here — the natural extension is to move this to **Redis** so the counter
  is shared across multiple instances of `fraud-check-service` and survives restarts; a good thing to
  mention if asked "how would you scale this?").

**4. Closing the loop via REST callback, not a shared database**
`notification-service` calls back into `transaction-service`'s internal endpoint to set the final status
(`APPROVED`/`DECLINED`), rather than services quietly writing into each other's tables. Each service owns
its own data.

**5. Kafka message keys**
Events are published keyed by `transactionRef`, guaranteeing all events for the same transaction land on
the same partition and are processed **in order**.

**6. Retry + dead-letter topics (fault tolerance)**
Both consumers (`fraud-check-service` and `notification-service`) are wired with a `DefaultErrorHandler` +
`DeadLetterPublishingRecoverer`. If processing a message fails — a downstream call throws, or the payload
fails to deserialize — Kafka retries it twice (1-second backoff), then publishes it to a dedicated
`.DLT` topic (`transactions.created.DLT`, `transactions.processed.DLT`) instead of losing it or retrying
forever. This is what makes the event-driven flow genuinely fault-tolerant rather than just "usually works."

## Running it locally

**Prerequisites:** Docker, Java 17, Maven.

```bash
# 1. Start Kafka, Zookeeper, MySQL
docker-compose up -d

# 2. Run each service in its own terminal
cd transaction-service   && mvn spring-boot:run
cd fraud-check-service   && mvn spring-boot:run
cd notification-service  && mvn spring-boot:run
```

Kafka UI is available at `http://localhost:8080` if you want to watch messages flow through
`transactions.created` and `transactions.processed` in real time.

## Testing

`fraud-check-service` includes unit tests for the rule engine (`FraudRuleEngineTest`), covering:
- Normal transactions get approved
- Transactions above the high-value threshold get declined
- Boundary case: a transaction exactly at the threshold is still approved
- The 6th transaction from the same sender within the rolling window gets declined (velocity check)
- Velocity limits are tracked independently per sender

Run with:
```bash
cd fraud-check-service
mvn test
```

## Trying it out

**Create a transaction:**
```bash
curl -X POST http://localhost:8081/api/v1/transactions \
  -H "Content-Type: application/json" \
  -d '{
        "transactionRef": "txn-1001",
        "senderAccountId": "acc-A",
        "receiverAccountId": "acc-B",
        "amount": 2500.00,
        "currency": "USD",
        "remarks": "Invoice #4521"
      }'
```

Response is `201 Created` with status `PENDING`.

**Check the final status a moment later** (once fraud-check-service and notification-service have
processed it):
```bash
curl http://localhost:8081/api/v1/transactions/txn-1001
```
Status will now be `APPROVED` or `DECLINED`.

**Retry the same request** (idempotency check):
```bash
curl -X POST http://localhost:8081/api/v1/transactions \
  -H "Content-Type: application/json" \
  -d '{"transactionRef": "txn-1001", "senderAccountId": "acc-A", "receiverAccountId": "acc-B", "amount": 2500.00, "currency": "USD"}'
```
Returns `409 Conflict` — the duplicate is rejected.

**Trigger the high-value decline rule:**
```bash
curl -X POST http://localhost:8081/api/v1/transactions \
  -H "Content-Type: application/json" \
  -d '{"transactionRef": "txn-1002", "senderAccountId": "acc-A", "receiverAccountId": "acc-B", "amount": 250000.00, "currency": "USD"}'
```

**Trigger the velocity-check decline rule:** send 6+ requests with the same `senderAccountId` and different
`transactionRef`s within a minute.

## Possible extensions

These are natural next steps to mention if asked how you'd take this further:
- Move fraud-check velocity state to Redis for multi-instance consistency.
- Add a monitoring/alerting hook on the `.DLT` topics (e.g. Slack/email alert when a message lands there).
- Add Spring Security (JWT) on the public-facing endpoint.
- Add distributed tracing (e.g. Micrometer + Zipkin) to follow a transaction across all three services.
- Containerize each service with its own Dockerfile and add them to `docker-compose.yml`.

## Tech stack

Java 17 · Spring Boot 3 · Spring Web · Spring Data JPA · Spring Kafka · MySQL 8 · Apache Kafka · Docker Compose
