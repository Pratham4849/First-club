# Membership Service

A production-grade Spring Boot backend for a tiered subscription membership system. Users subscribe to a billing plan, get placed on a membership tier based on their order history and cohort, and their tier is automatically re-evaluated every time they place an order and on a scheduled hourly sweep.

## Stack

| Layer | Technology |
|---|---|
| Runtime | Java 21 / Spring Boot 3.4.1 |
| Primary DB | PostgreSQL 16 (JPA + Hibernate) |
| Async pipeline | Apache Kafka 7.5 (Confluent) |
| Audit + Cache + Cohorts | Apache Cassandra 4 |
| Feature flags | Unleash 5 |
| Build | Gradle 9.2 |
| API docs | SpringDoc / Swagger UI |

---

## Prerequisites

| Tool | Version | Check |
|---|---|---|
| Java (JDK) | 21 | `java -version` |
| Docker Desktop | 4.x+ | `docker --version` |
| Docker Compose | v2 (bundled with Desktop) | `docker compose version` |
| curl + jq | any | `curl --version && jq --version` |

> **macOS with Homebrew:**
> ```bash
> brew install openjdk@21 jq
> echo 'export JAVA_HOME=/opt/homebrew/Cellar/openjdk@21/21.0.10/libexec/openjdk.jdk/Contents/Home' >> ~/.zshrc
> source ~/.zshrc
> ```
>
> **Windows (Winget):**
> ```powershell
> winget install Microsoft.OpenJDK.21
> winget install jqlang.jq
> ```

---

## Project Structure

```
membership-service/
├── docker/
│   └── init-db.sql                  # Creates unleashdb in Postgres on first run
├── src/main/java/com/membership/
│   ├── MembershipApplication.java
│   ├── config/                      # Cassandra, Kafka, Unleash, OpenAPI, DataInitializer
│   ├── common/
│   │   ├── dto/ApiResponse.java     # Unified response envelope
│   │   ├── entity/BaseEntity.java   # id, createdAt, updatedAt (JPA auditing)
│   │   ├── exception/               # Custom exceptions + GlobalExceptionHandler
│   │   └── util/MembershipDateUtils.java
│   ├── feature_user/                # User creation, lookup
│   ├── feature_order/               # Order recording + Kafka producer
│   └── feature_membership/
│       ├── controller/              # REST endpoints
│       ├── service/                 # Interfaces + implementations
│       ├── entity/                  # JPA: MembershipPlan, MembershipTier, UserMembership, ...
│       ├── strategy/                # TierEvaluationEngine + 3 strategies
│       ├── messaging/               # Kafka producers and consumers
│       ├── history/                 # Cassandra: audit log
│       ├── cache/                   # Cassandra: active membership cache (TTL)
│       └── cohort/                  # Cassandra: user cohort assignments
├── build.gradle
├── docker-compose.yml
├── commands.md                      # All curl / Kafka / Cassandra / psql commands
├── DOC_REQ.md                       # Architecture decision record (technical)
└── DOC2.md                          # Design rationale with flow diagrams
```

---

## Quick Start

### 1. Clone and enter the project

```bash
git clone <repo-url>
cd membership-service
```

### 2. Start infrastructure

```bash
docker compose up -d
```

This starts: PostgreSQL 16, Zookeeper, Kafka, Cassandra 4, Unleash 5.

Cassandra takes ~60 seconds to be fully ready. Wait for it before starting the app:

```bash
until docker exec projtest-cassandra-1 cqlsh -e "describe keyspaces" > /dev/null 2>&1; do
  echo "Waiting for Cassandra..."; sleep 5
done && echo "Cassandra is ready"
```

### 3. Verify all services are up

```bash
docker compose ps
```

Expected: all containers in `running` or `healthy` state.

```
NAME                      STATUS
projtest-postgres-1       running (healthy)
projtest-zookeeper-1      running
projtest-kafka-1          running
projtest-cassandra-1      running (healthy)
projtest-unleash-1        running
```

### 4. Build the app

```bash
JAVA_HOME=/opt/homebrew/Cellar/openjdk@21/21.0.10/libexec/openjdk.jdk/Contents/Home \
  ./gradlew build -x test
```

### 5. Run

```bash
JAVA_HOME=/opt/homebrew/Cellar/openjdk@21/21.0.10/libexec/openjdk.jdk/Contents/Home \
  ./gradlew bootRun
```

On startup the app will:
- Connect to PostgreSQL and apply DDL (`ddl-auto=update`)
- Create Cassandra keyspace `membership_ks` and all three tables
- Create Kafka topics `orders.placed` and `memberships.changed`
- Seed reference data (plans, tiers, 3 test users, cohort assignments) via `DataInitializer` on the `dev` profile

### 6. Verify the app is running

```bash
curl -s http://localhost:8080/api/v1/membership/plans | jq '.data[] | .name'
```

Expected output:
```
"Monthly"
"Quarterly"
"Yearly"
```

**Swagger UI:** `http://localhost:8080/swagger-ui.html`

---

## Service URLs

| Service | URL | Credentials |
|---|---|---|
| App API | `http://localhost:8080` | — |
| Swagger UI | `http://localhost:8080/swagger-ui.html` | — |
| OpenAPI JSON | `http://localhost:8080/api-docs` | — |
| Unleash dashboard | `http://localhost:4242` | `admin` / `unleash4all` |
| PostgreSQL | `localhost:5432` | `membership_user` / `membership_pass` |
| Kafka broker | `localhost:9092` | — |
| Cassandra | `localhost:9042` | — (no auth in dev) |

---

## Configuration

All configuration lives in `src/main/resources/application.properties`. The `dev` Spring profile is active by default and enables the data seeder.

### Full configuration reference

```properties
# Server
server.port=8080
spring.profiles.active=dev

# PostgreSQL
spring.datasource.url=jdbc:postgresql://localhost:5432/membershipdb
spring.datasource.username=membership_user
spring.datasource.password=membership_pass
spring.datasource.driver-class-name=org.postgresql.Driver
spring.jpa.hibernate.ddl-auto=update          # change to 'validate' in production
spring.jpa.open-in-view=false
spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect

# Kafka
spring.kafka.bootstrap-servers=localhost:9092
spring.kafka.consumer.group-id=membership-service
spring.kafka.consumer.auto-offset-reset=earliest
spring.kafka.producer.key-serializer=org.apache.kafka.common.serialization.StringSerializer
spring.kafka.producer.value-serializer=org.springframework.kafka.support.serializer.JsonSerializer
spring.kafka.consumer.key-deserializer=org.apache.kafka.common.serialization.StringDeserializer
spring.kafka.consumer.value-deserializer=org.springframework.kafka.support.serializer.JsonDeserializer
spring.kafka.consumer.properties.spring.json.trusted.packages=com.membership.*

# Cassandra
spring.cassandra.contact-points=localhost
spring.cassandra.port=9042
spring.cassandra.keyspace-name=membership_ks
spring.cassandra.local-datacenter=datacenter1

# Unleash
unleash.api.url=http://localhost:4242/api/
unleash.api.key=default:development.unleash-insecure-api-token
unleash.app-name=membership-service

# Scheduling
spring.task.scheduling.pool.size=2
membership.tier.evaluation.cron=0 0 * * * *   # hourly bulk tier re-evaluation

# Kafka topics
membership.kafka.topic.orders=orders.placed
membership.kafka.topic.membership-changed=memberships.changed

# Cache TTL safety buffer (seconds before membership end date to expire the cache)
membership.cache.ttl-buffer-seconds=60
```

### To point at external infrastructure, change only these properties

```properties
# External Postgres
spring.datasource.url=jdbc:postgresql://your-db-host:5432/membershipdb

# External Kafka
spring.kafka.bootstrap-servers=your-kafka-host:9092

# External Cassandra
spring.cassandra.contact-points=your-cassandra-host
spring.cassandra.local-datacenter=your-dc-name

# External Unleash
unleash.api.url=https://your-unleash-instance/api/
unleash.api.key=your-api-token
```

---

## Docker Compose — What Each Service Does

```yaml
postgres:     PostgreSQL 16 — primary relational database. Also hosts unleashdb
              (created by docker/init-db.sql on first start)

zookeeper:    Kafka coordination — required by Confluent Kafka

kafka:        Confluent Kafka 7.5 — two topics: orders.placed, memberships.changed
              Advertised on localhost:9092 for the app, kafka:29092 internally

cassandra:    Cassandra 4 — three tables inside membership_ks keyspace:
              active_membership_cache, membership_audit_log, user_cohorts
              Takes ~60s to be healthy on first start

unleash:      Unleash 5 feature flag server — controls tier evaluation engine
              and per-cohort flag gates
              Stores its own data in unleashdb (separate from membershipdb)
```

### docker-compose.yml at a glance

```yaml
services:
  postgres:
    image: postgres:16
    environment:
      POSTGRES_USER: membership_user
      POSTGRES_PASSWORD: membership_pass
      POSTGRES_DB: membershipdb
    ports: ["5432:5432"]
    volumes: [./docker/init-db.sql:/docker-entrypoint-initdb.d/init-db.sql]
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U membership_user -d membershipdb"]

  zookeeper:
    image: confluentinc/cp-zookeeper:7.5.0
    environment: {ZOOKEEPER_CLIENT_PORT: 2181}

  kafka:
    image: confluentinc/cp-kafka:7.5.0
    depends_on: [zookeeper]
    ports: ["9092:9092"]
    environment:
      KAFKA_BROKER_ID: 1
      KAFKA_ZOOKEEPER_CONNECT: zookeeper:2181
      KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://kafka:29092,PLAINTEXT_HOST://localhost:9092
      KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1

  cassandra:
    image: cassandra:4
    ports: ["9042:9042"]
    environment:
      CASSANDRA_CLUSTER_NAME: membership-cluster
      CASSANDRA_DC: datacenter1
    healthcheck:
      test: ["CMD-SHELL", "cqlsh -e 'describe keyspaces' || exit 1"]
      interval: 30s
      start_period: 60s

  unleash:
    image: unleashorg/unleash-server:5
    depends_on: {postgres: {condition: service_healthy}}
    ports: ["4242:4242"]
    environment:
      DATABASE_URL: postgresql://membership_user:membership_pass@postgres:5432/unleashdb
      INIT_CLIENT_API_TOKENS: "default:development.unleash-insecure-api-token"
```

---

## Seeded Data (dev profile)

On first run with `spring.profiles.active=dev`, `DataInitializer` populates:

### Billing Plans (PostgreSQL)

| ID | Type | Name | Price | Duration |
|---|---|---|---|---|
| 1 | MONTHLY | Monthly | $9.99 | 30 days |
| 2 | QUARTERLY | Quarterly | $24.99 | 90 days |
| 3 | YEARLY | Yearly | $89.99 | 365 days |

### Membership Tiers (PostgreSQL)

| ID | Type | Criteria | Benefits |
|---|---|---|---|
| 1 | SILVER | 1+ orders (all-time) | Free delivery on orders > $100 |
| 2 | GOLD | 10+ orders in 90d OR $500+ spend in 90d | Free delivery > $50, 5% discount |
| 3 | PLATINUM | 25+ orders in 90d OR $2000+ spend in 90d OR PREMIUM_CUSTOMER cohort | Always free delivery, 10% discount, priority support |

### Test Users (PostgreSQL)

| ID | Name | Email |
|---|---|---|
| 1 | Alice | alice@example.com |
| 2 | Bob | bob@example.com |
| 3 | Carol | carol@example.com |

### Cohort Assignments (Cassandra)

| User | Cohort |
|---|---|
| Bob (ID 2) | LOYAL |
| Carol (ID 3) | PREMIUM_CUSTOMER |

Carol immediately qualifies for PLATINUM tier if subscribed — she's in the `PREMIUM_CUSTOMER` cohort which is a direct PLATINUM criterion.

---

## API Endpoints Reference

### Users

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/v1/users` | Create user |
| `GET` | `/api/v1/users` | List all users |
| `GET` | `/api/v1/users/{id}` | Get user by ID |

### Membership Catalog

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/v1/membership/plans` | All billing plans |
| `GET` | `/api/v1/membership/tiers` | All tiers with benefits |

### Memberships

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/v1/users/{userId}/memberships` | Subscribe |
| `GET` | `/api/v1/users/{userId}/memberships` | Get active membership (cache-first) |
| `PATCH` | `/api/v1/users/{userId}/memberships/plan` | Change billing plan |
| `PATCH` | `/api/v1/users/{userId}/memberships/tier` | Manually change tier |
| `DELETE` | `/api/v1/users/{userId}/memberships` | Cancel |
| `GET` | `/api/v1/users/{userId}/memberships/history` | Audit history (from Cassandra) |

### Orders

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/v1/users/{userId}/orders` | Record order (triggers async tier evaluation via Kafka) |

### All responses follow this envelope

```json
{
  "success": true,
  "message": "Optional message",
  "data": { },
  "timestamp": "2024-01-15T10:30:00"
}
```

---

## Unleash Feature Flags Setup

The Unleash server starts automatically with a pre-issued API token. The app connects to it but does not require any flags to be configured — all flags default to `true` in code (`isEnabled(flag, true)`) so everything works out of the box.

To set up flags explicitly via the Unleash dashboard:

1. Go to `http://localhost:4242`
2. Log in: `admin` / `unleash4all`
3. Create project `default` (already exists)
4. Create the following flags:

| Flag Name | Type | Purpose |
|---|---|---|
| `tier.evaluation.enabled` | Release | Master kill switch for the evaluation engine |
| `tier.cohort.premium_customer` | Release | Gate PLATINUM promotion for PREMIUM_CUSTOMER cohort |
| `tier.cohort.loyal` | Release | Gate tier rule for LOYAL cohort |

Enable them in the `development` environment.

To create flags via API (no UI needed):
```bash
curl -s -X POST http://localhost:4242/api/admin/projects/default/features \
  -H "Content-Type: application/json" \
  -H "Authorization: default:development.unleash-insecure-api-token" \
  -d '{"name": "tier.evaluation.enabled", "type": "release"}' | jq .

curl -s -X POST \
  "http://localhost:4242/api/admin/projects/default/features/tier.evaluation.enabled/environments/development/on" \
  -H "Authorization: default:development.unleash-insecure-api-token"
```

---

## Verifying Everything Works

Run these in order after `bootRun` is showing `Started MembershipApplication`:

```bash
# 1. Catalog is accessible
curl -s http://localhost:8080/api/v1/membership/plans | jq '.success'
# Expected: true

# 2. Subscribe user 1 to monthly plan, silver tier
curl -s -X POST http://localhost:8080/api/v1/users/1/memberships \
  -H "Content-Type: application/json" \
  -d '{"planId": 1, "tierId": 1}' | jq '{status: .data.status, tier: .data.tier.tierType}'
# Expected: {"status": "ACTIVE", "tier": "SILVER"}

# 3. Cache miss (hits PostgreSQL)
curl -s http://localhost:8080/api/v1/users/1/memberships | jq '.data.tier.tierType'
# Expected: "SILVER"

# 4. Cache hit (served from Cassandra — faster)
curl -s http://localhost:8080/api/v1/users/1/memberships | jq '.data.tier.tierType'
# Expected: "SILVER"

# 5. Place an order (fires Kafka event → tier consumer evaluates)
curl -s -X POST http://localhost:8080/api/v1/users/1/orders \
  -H "Content-Type: application/json" \
  -d '{"orderAmount": 75.00, "description": "Test order"}' | jq '.success'
# Expected: true

# 6. Check audit history is being written to Cassandra
sleep 2
curl -s http://localhost:8080/api/v1/users/1/memberships/history | \
  jq '.data | length'
# Expected: 1 (the subscription event)

# 7. Verify Cassandra cache has the entry
docker exec -it projtest-cassandra-1 \
  cqlsh -e "SELECT user_id, TTL(membership_json) FROM membership_ks.active_membership_cache;"
# Expected: row with user_id=1 and a TTL value

# 8. Verify Kafka topics are receiving messages
docker exec -it projtest-kafka-1 \
  kafka-consumer-groups --bootstrap-server localhost:9092 \
  --describe --group membership-tier-eval
# Expected: shows the orders.placed topic with LAG=0 (consumer caught up)
```

---

## Troubleshooting

### Cassandra not ready — `NoNodeAvailableException`

Cassandra takes 60–90 seconds to fully start. Wait and retry:
```bash
until docker exec projtest-cassandra-1 cqlsh -e "describe keyspaces" > /dev/null 2>&1; do
  echo "Waiting..."; sleep 5
done
```

### Unleash connection error on startup

The app logs a warning if Unleash is unreachable. This is non-fatal — all feature flags default to `true`. Check Unleash is running:
```bash
curl -s http://localhost:4242/health | jq .
```

### Kafka consumer not receiving messages

Check the consumer group is active:
```bash
docker exec -it projtest-kafka-1 \
  kafka-consumer-groups --bootstrap-server localhost:9092 --list
```
If the group isn't listed, the app hasn't connected yet. Give it a few seconds after startup.

### DataInitializer runs twice, unique constraint error

The seeder checks `planRepository.count() > 0` before inserting — it won't re-seed if data already exists. If you see a constraint error, the database has partial data. Run a full reset:
```bash
docker exec -it projtest-postgres-1 \
  psql -U membership_user -d membershipdb \
  -c "TRUNCATE user_memberships, user_orders, users, tier_benefits, tier_criteria, membership_tiers, membership_plans RESTART IDENTITY CASCADE;"
```
Then restart the app.

### Compile fails — `cannot find symbol` for Lombok-generated methods

This is caused by the `configurations { compileOnly { extendsFrom annotationProcessor } }` block in Gradle 9. Ensure `build.gradle` does NOT contain that block. The correct setup is:
```groovy
compileOnly 'org.projectlombok:lombok'
annotationProcessor 'org.projectlombok:lombok'
```
Both declared independently, no `configurations` block.

### `JAVA_HOME` not set or wrong version

```bash
# Verify Java 21 is being used
java -version          # should say openjdk 21.x.x
echo $JAVA_HOME        # should point to JDK 21

# Force it for Gradle
JAVA_HOME=/path/to/jdk21 ./gradlew bootRun
```

---

## Building for Production

```bash
# Build fat JAR
JAVA_HOME=/opt/homebrew/Cellar/openjdk@21/21.0.10/libexec/openjdk.jdk/Contents/Home \
  ./gradlew bootJar

# Run the JAR
java -jar build/libs/membership-service-1.0.0.jar \
  --spring.profiles.active=prod \
  --spring.datasource.url=jdbc:postgresql://prod-db:5432/membershipdb \
  --spring.datasource.username=... \
  --spring.datasource.password=... \
  --spring.kafka.bootstrap-servers=prod-kafka:9092 \
  --spring.cassandra.contact-points=prod-cassandra \
  --unleash.api.url=https://prod-unleash/api/ \
  --unleash.api.key=...
```

In production, set `spring.jpa.hibernate.ddl-auto=validate` and manage schema with Flyway or Liquibase.

---

## Running Tests

```bash
JAVA_HOME=/opt/homebrew/Cellar/openjdk@21/21.0.10/libexec/openjdk.jdk/Contents/Home \
  ./gradlew test
```

---

## Docs in This Repo

| File | Contents |
|---|---|
| `README.md` | This file — setup, configuration, running |
| `commands.md` | All curl, Kafka, Cassandra, PostgreSQL, Unleash commands |
| `DOC_REQ.md` | Full architecture decision record — every design choice explained |
| `DOC2.md` | Design rationale with flow diagrams — written to explain the "why" |
