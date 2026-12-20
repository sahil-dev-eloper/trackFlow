# TrackFlow — Real-Time Delivery Status Tracker

> **Live Demo:** [`https://your-trackflow-app.onrender.com`](https://your-trackflow-app.onrender.com) *(replace with your Render URL after deploying)*

TrackFlow is a clean, interview-friendly delivery status tracking application built with **Spring Boot 4.2.1**, **Apache Kafka 4.4.0**, and **PostgreSQL 18**. Order status transitions are validated through a strict state machine and published to a single Kafka topic (`delivery.events`) keyed by `orderId`, then consumed independently by two consumer groups to update current order state and append an idempotent audit timeline. It ships as a single lightweight container with a built-in interactive HTML/JS demo UI so it runs smoothly inside a free **512 MB RAM** cloud container.

---

## Architecture

```mermaid
flowchart LR
    UI["Built-in Web UI / REST Client"] -->|"POST /api/orders\nPOST /api/orders/{id}/status"| API["OrderController + OrderService"]
    API -->|"Validate state & publish\nkey = orderId"| TOPIC["Kafka Topic: delivery.events\n(2 partitions)"]
    TOPIC -->|"Consumer Group 1\norder-status-group"| C1["OrderStatusConsumer\n(Monotonic step guard)"]
    TOPIC -->|"Consumer Group 2\ndelivery-history-group"| C2["DeliveryHistoryConsumer\n(Deduplicate by eventId)"]
    C1 -->|"UPDATE current_status"| DB1[("PostgreSQL\norders")]
    C2 -->|"INSERT timeline row"| DB2[("PostgreSQL\ndelivery_history")]
    UI -->|"GET /api/orders/{id}/timeline"| API
```

---

## Tech Stack & Exact Versions

| Layer | Technology / Version |
| :--- | :--- |
| **Language** | Java 21 LTS |
| **Framework** | Spring Boot `4.2.1` (`spring-boot-starter-webmvc`, `spring-boot-starter-kafka`, `spring-boot-starter-data-jpa`, `spring-boot-starter-validation`) |
| **JSON Serialization** | Spring Kafka `4.2.1` (`JacksonJsonSerializer`, `JacksonJsonDeserializer`, `ErrorHandlingDeserializer`) with Jackson `3.1.9` (`tools.jackson`) |
| **Message Broker (Local)** | Apache Kafka `4.4.0` (`apache/kafka:4.4.0`) in single-node KRaft mode |
| **Kafka Admin UI (Local)** | Kafbat UI (`ghcr.io/kafbat/kafka-ui:latest`) on port `8081` |
| **Database (Local)** | PostgreSQL `18` (`postgres:18`) initialized via `schema.sql` |
| **Live Cloud Target** | Render (512 MB Docker) + Neon PostgreSQL (SSL) + ntail Serverless Kafka (SASL/TLS) |

---

## Why This Architecture?

- **Partitioning by `orderId`:** Every Kafka event is sent with `orderId.toString()` as the message key. Kafka hashes the key so all events for a single order always land on the same partition and are processed strictly in order (`PACKED` can never be overtaken by `OUT_FOR_DELIVERY`).
- **Fan-Out via 2 Consumer Groups:** `order-status-group` maintains the fast lookup state in `orders`, while `delivery-history-group` independently records every historical hop in `delivery_history`. Each group tracks its own offsets without blocking the other.
- **Idempotency & Replay Safety:** Kafka guarantees *at-least-once* delivery, meaning messages can be replayed on consumer restarts. `DeliveryHistoryConsumer` enforces uniqueness via `event_id` (`UNIQUE` constraint + `existsByEventId`), and `OrderStatusConsumer` uses a monotonic guard (`newStatus.step > currentStatus.step`) so stale replays never roll back an order.
- **`202 Accepted` Asynchronous Updates:** `POST /api/orders/{id}/status` validates the state transition synchronously, queues the event in Kafka, and returns `202 Accepted` immediately—cleanly decoupling HTTP request latency from consumer database writes.

---

## API Reference

| Method | Endpoint | Description | Status Codes |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/health` | Liveness / health check for Render & wake-up pings | `200 OK` |
| `POST` | `/api/orders` | Create an order (`PLACED`) & emit initial Kafka event | `201 Created`, `400 Bad Request` |
| `GET` | `/api/orders` | List latest 50 orders (`created_at DESC`) | `200 OK` |
| `GET` | `/api/orders/{orderId}` | Get current order details | `200 OK`, `404 Not Found` |
| `POST` | `/api/orders/{orderId}/status` | Validate transition & queue event to Kafka | `202 Accepted`, `404`, `409 Conflict`, `503` |
| `GET` | `/api/orders/{orderId}/timeline` | Get order + chronological Kafka history entries | `200 OK`, `404 Not Found` |

### Sample `curl` Requests

**Create an order:**
```bash
curl -X POST http://localhost:8080/api/orders \
  -H "Content-Type: application/json" \
  -d '{"customerName":"Aarav Sharma","itemName":"Mechanical Keyboard","destination":"Bengaluru, KA"}'
```

Response (`201 Created`):
```json
{
  "id": "b6c2a2c7-6f68-4f1b-9a8d-7d5c2b93e111",
  "customerName": "Aarav Sharma",
  "itemName": "Mechanical Keyboard",
  "destination": "Bengaluru, KA",
  "currentStatus": "PLACED",
  "createdAt": "2026-01-01T10:00:00Z",
  "updatedAt": "2026-01-01T10:00:00Z"
}
```

**Advance order status (`PLACED` → `PACKED`):**
```bash
curl -X POST http://localhost:8080/api/orders/b6c2a2c7-6f68-4f1b-9a8d-7d5c2b93e111/status \
  -H "Content-Type: application/json" \
  -d '{"status":"PACKED","locationNote":"Sorted at Delhi Hub"}'
```

Response (`202 Accepted`):
```json
{
  "orderId": "b6c2a2c7-6f68-4f1b-9a8d-7d5c2b93e111",
  "requestedStatus": "PACKED",
  "eventId": "4f8d21e4-1234-4a5b-8c9d-001122334455",
  "message": "Status event queued"
}
```

**Invalid transition example (`PACKED` → `DELIVERED` returns `409 Conflict`):**
```json
{
  "error": "INVALID_TRANSITION",
  "message": "Invalid status transition from PACKED to DELIVERED",
  "timestamp": "2026-01-01T10:02:00Z"
}
```

---

## Local Quick Start

### Prerequisites
- Java 21+
- Docker Desktop (or Docker Engine with Compose)

### macOS / Linux (Bash)
```bash
# 1. Start Apache Kafka 4.4.0 (KRaft), PostgreSQL 18, and Kafbat UI
docker compose up -d

# 2. Run the Spring Boot app (uses `local` profile by default)
./mvnw spring-boot:run
```

### Windows (PowerShell)
```powershell
# 1. Start Apache Kafka 4.4.0 (KRaft), PostgreSQL 18, and Kafbat UI
docker compose up -d

# 2. Run the Spring Boot app (uses `local` profile by default)
.\mvnw.cmd spring-boot:run
```

### Open in Browser
- **TrackFlow Interactive Tracker:** [http://localhost:8080](http://localhost:8080)
- **Kafbat Kafka UI:** [http://localhost:8081](http://localhost:8081) (inspect `delivery.events` partitions, messages keyed by `orderId`, and consumer lag for `order-status-group` and `delivery-history-group`)

---

## Live Deployment Guide ($0 / month)

Deploy TrackFlow for free using **Neon** (Postgres), **ntail** (Serverless Kafka), and **Render** (Docker Web Service):

### 1. Create Free PostgreSQL on Neon
1. Sign in to [Neon](https://neon.tech) and create a new project/database (e.g., `trackflow`).
2. Copy the connection details and construct the JDBC URL:
   - `DATABASE_URL`: `jdbc:postgresql://<your-neon-host>/<your-db>?sslmode=require`
   - `DB_USERNAME`: your Neon role name
   - `DB_PASSWORD`: your Neon password
3. On startup, Spring Boot automatically creates `orders` and `delivery_history` via `src/main/resources/schema.sql`.

### 2. Create Free Serverless Kafka on ntail
1. Sign in to [ntail](https://ntail.dev) and create a free Kafka cluster.
2. Create a topic named `delivery.events` with **2 partitions**.
3. Copy your **Bootstrap Server** (`<cluster>.ntail.dev:9092`) and **SASL username/password**.

### 3. Deploy Docker Web Service on Render
1. Push this repository to GitHub.
2. On [Render](https://render.com), click **New → Web Service**, connect your repo, and select **Docker** runtime (Free tier, 512 MB RAM).
3. Set **Health Check Path** to `/api/health`.
4. Add the following **Environment Variables** (see `.env.example` for reference):
   - `SPRING_PROFILES_ACTIVE=prod`
   - `DATABASE_URL=jdbc:postgresql://<your-neon-host>/<your-db>?sslmode=require`
   - `DB_USERNAME=<neon-user>`
   - `DB_PASSWORD=<neon-password>`
   - `DB_POOL_MAX=5`
   - `KAFKA_BOOTSTRAP_SERVERS=<your-ntail-bootstrap>:9092`
   - `KAFKA_TOPIC=delivery.events`
   - `APP_KAFKA_AUTO_CREATE_TOPIC=false`
   - `KAFKA_SECURITY_PROTOCOL=SASL_SSL`
   - `KAFKA_SASL_MECHANISM=PLAIN`
   - `KAFKA_SSL_ENDPOINT_ALGORITHM=https`
   - `KAFKA_SASL_JAAS_CONFIG=org.apache.kafka.common.security.plain.PlainLoginModule required username="<USER>" password="<PASS>";`
5. Deploy! Note that Render's free tier spins down after 15 minutes of inactivity, so the first request after idle may take ~45–60 seconds to wake up.

---

## Running Unit Tests

All unit tests run cleanly with JUnit 5 + Mockito without needing Docker or a live broker:

```bash
# macOS / Linux
./mvnw test
```

```powershell
# Windows PowerShell
.\mvnw.cmd test
```

---

## Interview Q&A Cheat Sheet

1. **Why use Kafka instead of updating both `orders` and `delivery_history` directly in the controller?**
   Decoupling via Kafka absorbs traffic spikes, keeps `POST /status` fast (`202 Accepted`), and lets multiple independent consumers react to the same domain event (`StatusChangedEvent`). Tomorrow we could add a third consumer group (e.g., `email-notification-group`) without touching the REST controller or `OrderService`.

2. **Why do we pass `orderId.toString()` as the Kafka message key?**
   Kafka guarantees message ordering *within a single partition*, not across all partitions. Keying by `orderId` ensures every event for a given order routes to the same partition so `PACKED`, `OUT_FOR_DELIVERY`, and `DELIVERED` are always consumed in exact order.

3. **Why use two separate consumer groups (`order-status-group` and `delivery-history-group`)?**
   In Kafka, consumers inside the *same* group share partitions (work queue / competing consumers), whereas *different* consumer groups each receive a full copy of every message (pub/sub fan-out). Two groups allow `OrderStatusConsumer` and `DeliveryHistoryConsumer` to maintain separate offsets and fail/retry independently.

4. **What happens if Kafka delivers the same message twice?**
   Kafka provides at-least-once delivery by default. `DeliveryHistoryConsumer` checks `existsByEventId(event.eventId())` and relies on a `UNIQUE` index on `delivery_history.event_id` to skip duplicates. `OrderStatusConsumer` applies a monotonic guard (`event.newStatus().getStep() > order.getCurrentStatus().getStep()`), so duplicate or out-of-order stale events are safely ignored.

5. **Why does `POST /api/orders/{id}/status` return `202 Accepted` instead of `200 OK`?**
   `202 Accepted` accurately communicates that the state transition was validated and queued in Kafka, while the database projections (`orders` and `delivery_history`) are updated asynchronously by the consumer groups milliseconds later.

6. **What is the trade-off of writing to PostgreSQL and Kafka in `createOrder()` without a Transactional Outbox?**
   In `createOrder()`, we commit the `orders` row to PostgreSQL first (so the foreign key in `delivery_history` exists before consumers read the event) and then publish `PLACED` to Kafka. The trade-off is that if the app crashes *after* saving the `orders` row but *before* Kafka acks, the order exists without a `PLACED` history row. In high-stakes production systems, you would solve that dual-write gap with the **Transactional Outbox Pattern** (writing the event to an `outbox` table in the same DB transaction and relaying it via Debezium or a poller). We intentionally skipped an outbox here to keep the codebase minimal and explainable line by line.

---

## Troubleshooting

- **Port already in use (`8080`, `8081`, `5432`, `9092`):** Check for existing local Postgres/Kafka instances or change `PORT` (e.g., `PORT=8090 ./mvnw spring-boot:run`).
- **Postgres 18 Docker volume error:** Postgres 18 official images expect the volume mounted at `/var/lib/postgresql` (not the older `/var/lib/postgresql/data`). `docker-compose.yml` is already configured correctly for Postgres 18.
- **ntail SASL JAAS error (`LoginModule` or auth failure):** Make sure `KAFKA_SASL_JAAS_CONFIG` includes the trailing semicolon `;` and double-quoted credentials, e.g.:
  `org.apache.kafka.common.security.plain.PlainLoginModule required username="..." password="...";`
  If your broker uses `SCRAM-SHA-256`, switch `KAFKA_SASL_MECHANISM=SCRAM-SHA-256` and `ScramLoginModule`.
- **Render 512 MB Out-Of-Memory (OOM) or slow cold start:** The `Dockerfile` bounds JVM heap with `-XX:MaxRAMPercentage=65.0 -XX:+UseSerialGC -Xss512k` and `application.yml` caps HikariCP at `DB_POOL_MAX=5` connections. Free Render instances sleep after inactivity—hit `/api/health` to wake the service up.
