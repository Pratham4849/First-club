# Commands Reference

Everything you need to operate, test, debug, and reset this service — from a cold start to tearing it all down.

> **Base URL:** `http://localhost:8080`  
> **Swagger UI:** `http://localhost:8080/swagger-ui.html`  
> **Unleash UI:** `http://localhost:4242` (admin / unleash4all)

---

## Postman Setup

All HTTP requests in this guide use the **Membership Service** Postman collection.

### Import the collection

1. Open Postman → **Import** → drag in `membership-service.postman_collection.json`
2. The collection appears as **Membership Service** in your sidebar

### Configure collection variables

Click the collection → **Variables** tab and set:

| Variable | Initial Value | Notes |
|---|---|---|
| `baseUrl` | `http://localhost:8080` | App base URL |
| `unleashUrl` | `http://localhost:4242` | Unleash admin API |
| `unleashToken` | `default:development.unleash-insecure-api-token` | Dev token |
| `userId` | _(auto-set)_ | Captured when you run **Create User** |
| `planId` | _(auto-set)_ | Captured when you run **Get Plans** |
| `tierId` | _(auto-set)_ | Captured when you run **Get Tiers** |

> **Auto-capture:** Create User → saves `userId`. Get Plans → saves `monthlyPlanId`, `quarterlyPlanId`, `yearlyPlanId`. Get Tiers → saves `silverTierId`, `goldTierId`, `platinumTierId`. Run these first and all downstream requests will wire up automatically.

### Recommended run order (first-time setup)

```
01 — Users → Get All Users
01 — Users → Create User
02 — Membership Catalog → Get All Plans      ← saves plan IDs
02 — Membership Catalog → Get All Tiers      ← saves tier IDs
03 — Memberships → Subscribe (Monthly/Silver)
```

---

## Table of Contents

1. [API — Users](#1-api--users)
2. [API — Membership Catalog](#2-api--membership-catalog)
3. [API — Memberships](#3-api--memberships)
4. [API — Orders](#4-api--orders)
5. [Error Scenarios](#5-error-scenarios)
6. [Full End-to-End Scenario (Collection Runner)](#6-full-end-to-end-scenario-collection-runner)
7. [Kafka Operations](#7-kafka-operations)
8. [Cassandra Operations](#8-cassandra-operations)
9. [PostgreSQL Operations](#9-postgresql-operations)
10. [Unleash Feature Flag Operations](#10-unleash-feature-flag-operations)
11. [Reset & Wipe Procedures](#11-reset--wipe-procedures)
12. [Load / Bulk Mock Data](#12-load--bulk-mock-data)
13. [Health Checks](#13-health-checks)
14. [Docker Operations](#14-docker-operations)

---

## 1. API — Users

### Create a user

**Collection:** `01 — Users → Create User`

| Field | Value |
|---|---|
| Method | `POST` |
| URL | `{{baseUrl}}/api/v1/users` |

**Body (JSON):**
```json
{
  "email": "alice@example.com",
  "name": "Alice"
}
```

**Test assertions:** Status `201` · `data.id` auto-saved as `userId`

**Response (201)**
```json
{
  "success": true,
  "data": {
    "id": 1,
    "name": "Alice",
    "email": "alice@example.com"
  },
  "timestamp": "2024-01-15T10:30:00"
}
```

---

### Get all users

**Collection:** `01 — Users → Get All Users`

| Field | Value |
|---|---|
| Method | `GET` |
| URL | `{{baseUrl}}/api/v1/users` |

**Test assertions:** Status `200` · `success` is `true` · `data` is an array

---

### Get user by ID

**Collection:** `01 — Users → Get User by ID`

| Field | Value |
|---|---|
| Method | `GET` |
| URL | `{{baseUrl}}/api/v1/users/{{userId}}` |

**Test assertions:** Status `200` · `data.id` equals `userId`

---

### Create multiple test users (shell)

For bulk user creation, use the shell — Postman Collection Runner handles one request at a time:

```bash
for name in "Dave dave@test.com" "Eve eve@test.com" "Frank frank@test.com"; do
  n=$(echo $name | cut -d' ' -f1)
  e=$(echo $name | cut -d' ' -f2)
  curl -s -X POST http://localhost:8080/api/v1/users \
    -H "Content-Type: application/json" \
    -d "{\"email\": \"$e\", \"name\": \"$n\"}" | jq '.data.id'
done
```

---

## 2. API — Membership Catalog

### Get all billing plans

**Collection:** `02 — Membership Catalog → Get All Plans`

| Field | Value |
|---|---|
| Method | `GET` |
| URL | `{{baseUrl}}/api/v1/membership/plans` |

**Test assertions:** Status `200` · `data` has 3 plans · saves `monthlyPlanId`, `quarterlyPlanId`, `yearlyPlanId`

**Response (200)**
```json
{
  "success": true,
  "data": [
    { "id": 1, "planType": "MONTHLY",   "name": "Monthly",   "price": 9.99,  "durationDays": 30,  "description": "Billed monthly" },
    { "id": 2, "planType": "QUARTERLY", "name": "Quarterly", "price": 24.99, "durationDays": 90,  "description": "Billed every 3 months" },
    { "id": 3, "planType": "YEARLY",    "name": "Yearly",    "price": 89.99, "durationDays": 365, "description": "Billed annually" }
  ],
  "timestamp": "2024-01-15T10:30:00"
}
```

---

### Get all tiers (with benefits)

**Collection:** `02 — Membership Catalog → Get All Tiers`

| Field | Value |
|---|---|
| Method | `GET` |
| URL | `{{baseUrl}}/api/v1/membership/tiers` |

**Test assertions:** Status `200` · `data` has 3 tiers · saves `silverTierId`, `goldTierId`, `platinumTierId`

**Response (200)** — tiers ordered by rank descending (Platinum first)
```json
{
  "success": true,
  "data": [
    {
      "id": 3, "tierType": "PLATINUM", "name": "Platinum", "sortOrder": 3,
      "benefits": [
        { "benefitType": "FREE_DELIVERY",    "benefitValue": "0",  "description": "Always free delivery" },
        { "benefitType": "DISCOUNT",         "benefitValue": "10", "description": "10% discount on all orders" },
        { "benefitType": "PRIORITY_SUPPORT", "benefitValue": null, "description": "Priority customer support" }
      ]
    },
    {
      "id": 2, "tierType": "GOLD", "name": "Gold", "sortOrder": 2,
      "benefits": [
        { "benefitType": "FREE_DELIVERY", "benefitValue": "50", "description": "Free delivery on orders over $50" },
        { "benefitType": "DISCOUNT",      "benefitValue": "5",  "description": "5% discount on all orders" }
      ]
    },
    {
      "id": 1, "tierType": "SILVER", "name": "Silver", "sortOrder": 1,
      "benefits": [
        { "benefitType": "FREE_DELIVERY", "benefitValue": "100", "description": "Free delivery on orders over $100" }
      ]
    }
  ],
  "timestamp": "2024-01-15T10:30:00"
}
```

---

## 3. API — Memberships

### Subscribe a user (monthly plan, silver tier)

**Collection:** `03 — Memberships → Subscribe (Monthly/Silver)`

| Field | Value |
|---|---|
| Method | `POST` |
| URL | `{{baseUrl}}/api/v1/users/{{userId}}/memberships` |

**Body (JSON):**
```json
{
  "planId": "{{monthlyPlanId}}",
  "tierId": "{{silverTierId}}"
}
```

**Test assertions:** Status `201` · `message` equals `"Subscribed successfully"` · `data.status` equals `"ACTIVE"`

**Response (201)**
```json
{
  "success": true,
  "message": "Subscribed successfully",
  "data": {
    "id": 1,
    "userId": 1,
    "plan": { "id": 1, "planType": "MONTHLY", "name": "Monthly", "price": 9.99 },
    "tier": { "id": 1, "tierType": "SILVER", "name": "Silver" },
    "status": "ACTIVE",
    "startDate": "2024-01-15T10:30:00",
    "endDate": "2024-02-14T10:30:00",
    "autoRenew": true,
    "daysRemaining": 30,
    "activeBenefits": [
      { "benefitType": "FREE_DELIVERY", "benefitValue": "100", "description": "Free delivery on orders over $100" }
    ]
  },
  "timestamp": "2024-01-15T10:30:00"
}
```

---

### Subscribe to yearly plan, platinum tier

**Collection:** `03 — Memberships → Subscribe (Yearly/Platinum)`

| Field | Value |
|---|---|
| Method | `POST` |
| URL | `{{baseUrl}}/api/v1/users/{{userId}}/memberships` |

**Body (JSON):**
```json
{
  "planId": "{{yearlyPlanId}}",
  "tierId": "{{platinumTierId}}"
}
```

---

### Get active membership

**Collection:** `03 — Memberships → Get Active Membership`

| Field | Value |
|---|---|
| Method | `GET` |
| URL | `{{baseUrl}}/api/v1/users/{{userId}}/memberships` |

**Test assertions:** Status `200` · `data.status` equals `"ACTIVE"`

> First call hits PostgreSQL and writes to Cassandra cache. Second call is served directly from Cassandra. Send the request twice and compare response times in the **Timeline** tab.

---

### Upgrade billing plan (monthly → quarterly)

**Collection:** `03 — Memberships → Upgrade Plan (Quarterly)`

| Field | Value |
|---|---|
| Method | `PATCH` |
| URL | `{{baseUrl}}/api/v1/users/{{userId}}/memberships/plan` |

**Body (JSON):**
```json
{
  "newPlanId": "{{quarterlyPlanId}}"
}
```

**Test assertions:** Status `200` · `data.plan.planType` equals `"QUARTERLY"`

---

### Upgrade billing plan (quarterly → yearly)

**Collection:** `03 — Memberships → Upgrade Plan (Yearly)`

| Field | Value |
|---|---|
| Method | `PATCH` |
| URL | `{{baseUrl}}/api/v1/users/{{userId}}/memberships/plan` |

**Body (JSON):**
```json
{
  "newPlanId": "{{yearlyPlanId}}"
}
```

---

### Manually change tier (silver → gold)

**Collection:** `03 — Memberships → Change Tier (Gold)`

| Field | Value |
|---|---|
| Method | `PATCH` |
| URL | `{{baseUrl}}/api/v1/users/{{userId}}/memberships/tier` |

**Body (JSON):**
```json
{
  "newTierId": "{{goldTierId}}"
}
```

**Test assertions:** Status `200` · `data.tier.tierType` equals `"GOLD"`

---

### Manually change tier (gold → platinum)

**Collection:** `03 — Memberships → Change Tier (Platinum)`

| Field | Value |
|---|---|
| Method | `PATCH` |
| URL | `{{baseUrl}}/api/v1/users/{{userId}}/memberships/tier` |

**Body (JSON):**
```json
{
  "newTierId": "{{platinumTierId}}"
}
```

---

### Cancel membership

**Collection:** `03 — Memberships → Cancel Membership`

| Field | Value |
|---|---|
| Method | `DELETE` |
| URL | `{{baseUrl}}/api/v1/users/{{userId}}/memberships` |

**Test assertions:** Status `200` · `message` equals `"Membership cancelled"`

**Response (200)**
```json
{
  "success": true,
  "message": "Membership cancelled",
  "timestamp": "2024-01-15T10:30:00"
}
```

---

### Get membership history (Cassandra audit log)

**Collection:** `03 — Memberships → Get Membership History`

| Field | Value |
|---|---|
| Method | `GET` |
| URL | `{{baseUrl}}/api/v1/users/{{userId}}/memberships/history` |

**Test assertions:** Status `200` · `data` is an array · newest event is `CANCELLED` (clustering DESC)

**Response (200)**
```json
{
  "success": true,
  "data": [
    {
      "eventId": "550e8400-e29b-41d4-a716-446655440000",
      "changeType": "CANCELLED",
      "previousPlanId": 1,
      "newPlanId": 1,
      "previousTierId": 1,
      "newTierId": 1,
      "notes": "User requested cancellation",
      "occurredAt": "2024-01-15T10:45:00Z"
    },
    {
      "eventId": "550e8400-e29b-41d4-a716-446655440001",
      "changeType": "SUBSCRIBED",
      "previousPlanId": null,
      "newPlanId": 1,
      "previousTierId": null,
      "newTierId": 1,
      "notes": "New subscription",
      "occurredAt": "2024-01-15T10:30:00Z"
    }
  ],
  "timestamp": "2024-01-15T10:45:00"
}
```

---

## 4. API — Orders

### Place an order (triggers Kafka → tier evaluation)

**Collection:** `04 — Orders → Place Order`

| Field | Value |
|---|---|
| Method | `POST` |
| URL | `{{baseUrl}}/api/v1/users/{{userId}}/orders` |

**Body (JSON):**
```json
{
  "orderAmount": 75.50,
  "description": "Grocery run"
}
```

**Test assertions:** Status `201` · `message` equals `"Order recorded."`

**Response (201)**
```json
{
  "success": true,
  "message": "Order recorded.",
  "timestamp": "2024-01-15T10:30:00"
}
```

> After this request fires, a Kafka message lands on `orders.placed`. The `TierEvaluationConsumer` picks it up and calls `evaluateUserTier`. Wait ~1s then run **Get Active Membership** — if the order crossed a threshold, the tier will have auto-promoted.

---

### Place a high-value order (triggers GOLD/PLATINUM evaluation)

**Collection:** `04 — Orders → Place High-Value Order`

| Field | Value |
|---|---|
| Method | `POST` |
| URL | `{{baseUrl}}/api/v1/users/{{userId}}/orders` |

**Body (JSON):**
```json
{
  "orderAmount": 600.00,
  "description": "Electronics purchase"
}
```

---

### Place 10 rapid orders to trigger tier promotion (shell)

For rapid-fire load testing, use the shell — Collection Runner can iterate too but requires a CSV data file:

```bash
for i in $(seq 1 10); do
  curl -s -X POST http://localhost:8080/api/v1/users/1/orders \
    -H "Content-Type: application/json" \
    -d "{\"orderAmount\": 60.00, \"description\": \"Order $i\"}" | jq '.message'
  sleep 0.2
done

# Wait for Kafka consumer, then check tier
sleep 2 && curl -s http://localhost:8080/api/v1/users/1/memberships \
  | jq '{tier: .data.tier.tierType, status: .data.status}'
```

---

## 5. Error Scenarios

### Duplicate subscription (expect 409)

**Collection:** `05 — Error Scenarios → Duplicate Subscription (409)`

| Field | Value |
|---|---|
| Method | `POST` |
| URL | `{{baseUrl}}/api/v1/users/{{userId}}/memberships` |

**Body (JSON):**
```json
{
  "planId": "{{monthlyPlanId}}",
  "tierId": "{{silverTierId}}"
}
```

**Test assertions:** Status `409` · `success` is `false` · `message` contains `"already subscribed"`

> Run **Subscribe (Monthly/Silver)** first, then run this again — the second request should return 409.

**Response (409)**
```json
{
  "success": false,
  "message": "User 1 is already subscribed to an active membership",
  "timestamp": "2024-01-15T10:31:00"
}
```

---

### Non-existent user membership (expect 404)

**Collection:** `05 — Error Scenarios → User Not Found (404)`

| Field | Value |
|---|---|
| Method | `GET` |
| URL | `{{baseUrl}}/api/v1/users/999/memberships` |

**Test assertions:** Status `404` · `success` is `false` · `message` contains `"not found"`

**Response (404)**
```json
{
  "success": false,
  "message": "Membership not found for user 999",
  "timestamp": "2024-01-15T10:30:00"
}
```

---

### Change to same plan (expect 400)

**Collection:** `05 — Error Scenarios → Same Plan Change (400)`

| Field | Value |
|---|---|
| Method | `PATCH` |
| URL | `{{baseUrl}}/api/v1/users/{{userId}}/memberships/plan` |

**Body (JSON):**
```json
{
  "newPlanId": "{{monthlyPlanId}}"
}
```

**Test assertions:** Status `400` · `success` is `false` · `message` equals `"Already on this billing plan"`

**Response (400)**
```json
{
  "success": false,
  "message": "Already on this billing plan",
  "timestamp": "2024-01-15T10:30:00"
}
```

---

### Missing required field (expect 400)

**Collection:** `05 — Error Scenarios → Missing Field (400)`

| Field | Value |
|---|---|
| Method | `POST` |
| URL | `{{baseUrl}}/api/v1/users/{{userId}}/memberships` |

**Body (JSON):**
```json
{
  "planId": 1
}
```

**Test assertions:** Status `400` · `success` is `false`

---

### Invalid email format (expect 400)

**Collection:** `05 — Error Scenarios → Invalid Email (400)`

| Field | Value |
|---|---|
| Method | `POST` |
| URL | `{{baseUrl}}/api/v1/users` |

**Body (JSON):**
```json
{
  "email": "not-an-email",
  "name": "Test"
}
```

**Test assertions:** Status `400` · `success` is `false`

---

## 6. Full End-to-End Scenario (Collection Runner)

Run the complete membership lifecycle in one shot using the **Collection Runner**.

### Steps

1. Open Postman → select **Membership Service** collection → click **Run collection**
2. Select these requests in order (deselect everything else):

```
01 — Users → Create User
02 — Membership Catalog → Get All Plans
02 — Membership Catalog → Get All Tiers
03 — Memberships → Subscribe (Monthly/Silver)
03 — Memberships → Get Active Membership      ← run twice (cache miss then hit)
03 — Memberships → Get Active Membership
04 — Orders → Place Order                     ← set iterations: 10
03 — Memberships → Get Active Membership      ← check for tier promotion
03 — Memberships → Upgrade Plan (Yearly)
03 — Memberships → Get Membership History
03 — Memberships → Cancel Membership
```

3. Set **Delay** to `300ms` between requests to give Kafka time to process
4. Click **Run Membership Service**

### What to watch

- After the 10 order iterations, **Get Active Membership** should show `tierType: "GOLD"` (10 orders × $75.50 = $755 total value, crosses GOLD threshold)
- Membership History should show all events in reverse chronological order from Cassandra
- The Runner's test results panel will show pass/fail for every assertion

### Alternatively — shell script (full automation)

```bash
#!/bin/bash
BASE="http://localhost:8080"
H="Content-Type: application/json"

echo "=== 1. Browse catalog ==="
curl -s $BASE/api/v1/membership/plans | jq '.data[] | "\(.name) - $\(.price)/\(.durationDays) days"'
curl -s $BASE/api/v1/membership/tiers | jq '.data[] | "\(.name): \([.benefits[].description] | join(", "))"'

echo ""
echo "=== 2. Create user ==="
USER=$(curl -s -X POST $BASE/api/v1/users -H "$H" \
  -d '{"email":"test.user@demo.com","name":"Test User"}')
USER_ID=$(echo $USER | jq '.data.id')
echo "Created user ID: $USER_ID"

echo ""
echo "=== 3. Subscribe (monthly plan, silver tier) ==="
SUB=$(curl -s -X POST $BASE/api/v1/users/$USER_ID/memberships -H "$H" \
  -d '{"planId":1,"tierId":1}')
echo $SUB | jq '{status: .data.status, tier: .data.tier.tierType, ends: .data.endDate}'

echo ""
echo "=== 4. Get active membership (cache miss — first call) ==="
curl -s $BASE/api/v1/users/$USER_ID/memberships | jq '{tier: .data.tier.tierType, daysRemaining: .data.daysRemaining}'

echo ""
echo "=== 5. Get active membership (cache hit — second call) ==="
curl -s $BASE/api/v1/users/$USER_ID/memberships | jq '{tier: .data.tier.tierType}'

echo ""
echo "=== 6. Place 10 orders to trigger tier evaluation ==="
for i in $(seq 1 10); do
  curl -s -X POST $BASE/api/v1/users/$USER_ID/orders -H "$H" \
    -d "{\"orderAmount\":60.00,\"description\":\"Order $i\"}" > /dev/null
  printf "."
done
echo ""
echo "Orders placed. Waiting for Kafka consumer to evaluate tier..."
sleep 3

echo ""
echo "=== 7. Check tier after auto-promotion ==="
curl -s $BASE/api/v1/users/$USER_ID/memberships | jq '{tier: .data.tier.tierType, benefits: [.data.activeBenefits[].description]}'

echo ""
echo "=== 8. Upgrade billing plan to yearly ==="
curl -s -X PATCH $BASE/api/v1/users/$USER_ID/memberships/plan -H "$H" \
  -d '{"newPlanId":3}' | jq '{plan: .data.plan.name, newEndDate: .data.endDate}'

echo ""
echo "=== 9. View full membership history from Cassandra ==="
curl -s $BASE/api/v1/users/$USER_ID/memberships/history | \
  jq '.data[] | "\(.occurredAt) — \(.changeType)"'

echo ""
echo "=== 10. Cancel membership ==="
curl -s -X DELETE $BASE/api/v1/users/$USER_ID/memberships | jq .

echo ""
echo "=== Done. ==="
```

---

## 7. Kafka Operations

All Kafka CLI commands use the binaries inside the running Kafka container.

```bash
# Shell alias to avoid typing the full exec path every time
alias kexec='docker exec -it projtest-kafka-1'
```

### List all topics

```bash
docker exec -it projtest-kafka-1 \
  kafka-topics --bootstrap-server localhost:9092 --list
```

### Describe a topic (partitions, replication, offsets)

```bash
docker exec -it projtest-kafka-1 \
  kafka-topics --bootstrap-server localhost:9092 \
  --describe --topic orders.placed

docker exec -it projtest-kafka-1 \
  kafka-topics --bootstrap-server localhost:9092 \
  --describe --topic memberships.changed
```

### Watch live messages on orders.placed

```bash
docker exec -it projtest-kafka-1 \
  kafka-console-consumer \
  --bootstrap-server localhost:9092 \
  --topic orders.placed \
  --from-beginning \
  --property print.key=true \
  --property print.timestamp=true
```

### Watch live messages on memberships.changed

```bash
docker exec -it projtest-kafka-1 \
  kafka-console-consumer \
  --bootstrap-server localhost:9092 \
  --topic memberships.changed \
  --from-beginning \
  --property print.key=true \
  --property print.timestamp=true
```

### Count messages in a topic

```bash
# Total messages in orders.placed across all partitions
docker exec -it projtest-kafka-1 \
  kafka-run-class kafka.tools.GetOffsetShell \
  --broker-list localhost:9092 \
  --topic orders.placed \
  --time -1 | awk -F: '{sum += $3} END {print "Total messages: " sum}'
```

### Check consumer group lag (how far behind the consumer is)

```bash
# Tier evaluation consumer lag
docker exec -it projtest-kafka-1 \
  kafka-consumer-groups \
  --bootstrap-server localhost:9092 \
  --describe --group membership-tier-eval

# Audit consumer lag
docker exec -it projtest-kafka-1 \
  kafka-consumer-groups \
  --bootstrap-server localhost:9092 \
  --describe --group membership-audit
```

### List all consumer groups

```bash
docker exec -it projtest-kafka-1 \
  kafka-consumer-groups \
  --bootstrap-server localhost:9092 \
  --list
```

### Manually produce a test order event

```bash
docker exec -it projtest-kafka-1 \
  kafka-console-producer \
  --bootstrap-server localhost:9092 \
  --topic orders.placed \
  --property "parse.key=true" \
  --property "key.separator=:"
# Then type (key:json):
# 1:{"userId":1,"orderId":999,"amount":150.00,"occurredAt":"2024-01-15T10:00:00Z"}
```

### Reset consumer group offset to beginning (replay all messages)

```bash
# Stop the app first, then:
docker exec -it projtest-kafka-1 \
  kafka-consumer-groups \
  --bootstrap-server localhost:9092 \
  --group membership-tier-eval \
  --topic orders.placed \
  --reset-offsets --to-earliest --execute

docker exec -it projtest-kafka-1 \
  kafka-consumer-groups \
  --bootstrap-server localhost:9092 \
  --group membership-audit \
  --topic memberships.changed \
  --reset-offsets --to-earliest --execute
```

### Reset consumer group offset to latest (skip all pending messages)

```bash
docker exec -it projtest-kafka-1 \
  kafka-consumer-groups \
  --bootstrap-server localhost:9092 \
  --group membership-tier-eval \
  --topic orders.placed \
  --reset-offsets --to-latest --execute
```

### Delete and recreate a topic (full wipe)

```bash
docker exec -it projtest-kafka-1 \
  kafka-topics --bootstrap-server localhost:9092 \
  --delete --topic orders.placed

docker exec -it projtest-kafka-1 \
  kafka-topics --bootstrap-server localhost:9092 \
  --delete --topic memberships.changed

# Recreate (or let the app do it on restart via KafkaConfig @Bean)
docker exec -it projtest-kafka-1 \
  kafka-topics --bootstrap-server localhost:9092 \
  --create --topic orders.placed \
  --partitions 3 --replication-factor 1

docker exec -it projtest-kafka-1 \
  kafka-topics --bootstrap-server localhost:9092 \
  --create --topic memberships.changed \
  --partitions 3 --replication-factor 1
```

---

## 8. Cassandra Operations

### Open a CQL shell

```bash
docker exec -it projtest-cassandra-1 cqlsh
```

### Switch to the membership keyspace

```sql
USE membership_ks;
```

### List all tables

```sql
USE membership_ks;
DESCRIBE TABLES;
```

### Read the active membership cache

```sql
USE membership_ks;
SELECT user_id, membership_json, TTL(membership_json) AS ttl_seconds
FROM active_membership_cache;
```

### Read cache for a specific user

```sql
USE membership_ks;
SELECT user_id, TTL(membership_json) AS seconds_until_expiry
FROM active_membership_cache
WHERE user_id = 1;
```

### Read audit log for a user (newest first — clustering DESC)

```sql
USE membership_ks;
SELECT user_id, occurred_at, change_type, previous_tier_id, new_tier_id, notes
FROM membership_audit_log
WHERE user_id = 1;
```

### Read all cohort assignments

```sql
USE membership_ks;
SELECT * FROM user_cohorts;
```

### Check which cohorts a specific user belongs to

```sql
USE membership_ks;
SELECT cohort FROM user_cohorts WHERE user_id = 2;
```

### Add a user to a cohort manually

```sql
USE membership_ks;
INSERT INTO user_cohorts (user_id, cohort) VALUES (1, 'LOYAL');
```

### Remove a user from a cohort

```sql
USE membership_ks;
DELETE FROM user_cohorts WHERE user_id = 1 AND cohort = 'LOYAL';
```

### Evict a user's membership cache entry manually

```sql
USE membership_ks;
DELETE FROM active_membership_cache WHERE user_id = 1;
```

### Wipe the entire cache table

```sql
USE membership_ks;
TRUNCATE active_membership_cache;
```

### Wipe all audit logs

```sql
USE membership_ks;
TRUNCATE membership_audit_log;
```

### Wipe all cohort data

```sql
USE membership_ks;
TRUNCATE user_cohorts;
```

### Drop and recreate the keyspace (nuclear option)

```sql
DROP KEYSPACE IF EXISTS membership_ks;
-- Restart the app — CassandraConfig will recreate it with all tables
```

### Count rows in each table

```sql
USE membership_ks;
SELECT COUNT(*) FROM active_membership_cache;
SELECT COUNT(*) FROM membership_audit_log;
SELECT COUNT(*) FROM user_cohorts;
```

---

## 9. PostgreSQL Operations

### Open psql

```bash
docker exec -it projtest-postgres-1 \
  psql -U membership_user -d membershipdb
```

### Inspect the schema

```sql
\dt                         -- list all tables
\d user_memberships         -- describe table with indexes
\d membership_tiers
```

### View all active memberships

```sql
SELECT u.name, u.email, mp.name AS plan, mt.name AS tier,
       um.status, um.start_date, um.end_date, um.auto_renew
FROM user_memberships um
JOIN users u ON u.id = um.user_id
JOIN membership_plans mp ON mp.id = um.plan_id
JOIN membership_tiers mt ON mt.id = um.tier_id
WHERE um.status = 'ACTIVE';
```

### View all membership plans

```sql
SELECT * FROM membership_plans ORDER BY duration_days;
```

### View all tiers with their criteria

```sql
SELECT mt.name AS tier, tc.criteria_type, tc.threshold_value, tc.evaluation_period_days
FROM membership_tiers mt
JOIN tier_criteria tc ON tc.tier_id = mt.id
ORDER BY mt.sort_order;
```

### View all tier benefits

```sql
SELECT mt.name AS tier, tb.benefit_type, tb.benefit_value, tb.description
FROM membership_tiers mt
JOIN tier_benefits tb ON tb.tier_id = mt.id
ORDER BY mt.sort_order;
```

### Count orders per user

```sql
SELECT u.name, COUNT(uo.id) AS order_count, SUM(uo.order_amount) AS total_spend
FROM users u
LEFT JOIN user_orders uo ON uo.user_id = u.id
GROUP BY u.id, u.name
ORDER BY total_spend DESC NULLS LAST;
```

### Check orders in rolling 90-day window (what tier evaluation queries)

```sql
SELECT user_id, COUNT(*) AS orders_90d, SUM(order_amount) AS value_90d
FROM user_orders
WHERE order_date > NOW() - INTERVAL '90 days'
GROUP BY user_id;
```

### View version column (optimistic lock counter)

```sql
SELECT u.name, um.status, um.version, um.updated_at
FROM user_memberships um
JOIN users u ON u.id = um.user_id;
```

### Wipe all user data (keeps plans and tiers intact)

```sql
TRUNCATE user_memberships, user_orders, users RESTART IDENTITY CASCADE;
```

### Full reset — wipe everything including reference data

```sql
TRUNCATE user_memberships, user_orders, users,
         tier_benefits, tier_criteria, membership_tiers,
         membership_plans RESTART IDENTITY CASCADE;
-- Restart the app — DataInitializer will re-seed on dev profile
```

### Watch for new membership inserts in real time (psql)

```sql
-- Run in one terminal
SELECT um.id, u.email, mt.name AS tier, um.status, um.created_at
FROM user_memberships um
JOIN users u ON u.id = um.user_id
JOIN membership_tiers mt ON mt.id = um.tier_id
ORDER BY um.created_at DESC LIMIT 10;
-- \watch 2  (auto-refreshes every 2 seconds in psql)
```

---

## 10. Unleash Feature Flag Operations

### Unleash UI

Navigate to `http://localhost:4242`  
Default credentials: `admin` / `unleash4all`

---

### Create the master tier evaluation flag

**Collection:** `06 — Unleash Feature Flags → Create Tier Evaluation Flag`

| Field | Value |
|---|---|
| Method | `POST` |
| URL | `{{unleashUrl}}/api/admin/projects/default/features` |
| Authorization | `{{unleashToken}}` (header: `Authorization`) |

**Body (JSON):**
```json
{
  "name": "tier.evaluation.enabled",
  "description": "Master switch for tier auto-promotion engine",
  "type": "release",
  "enabled": true
}
```

**Test assertions:** Status `201` · `name` equals `"tier.evaluation.enabled"`

---

### Create a cohort-gated flag

**Collection:** `06 — Unleash Feature Flags → Create Cohort Flag`

| Field | Value |
|---|---|
| Method | `POST` |
| URL | `{{unleashUrl}}/api/admin/projects/default/features` |
| Authorization | `{{unleashToken}}` |

**Body (JSON):**
```json
{
  "name": "tier.cohort.premium_customer",
  "description": "Enables PLATINUM promotion for PREMIUM_CUSTOMER cohort",
  "type": "release"
}
```

---

### Enable a flag in the development environment

**Collection:** `06 — Unleash Feature Flags → Enable Flag (Dev)`

| Field | Value |
|---|---|
| Method | `POST` |
| URL | `{{unleashUrl}}/api/admin/projects/default/features/tier.evaluation.enabled/environments/development/on` |
| Authorization | `{{unleashToken}}` |

**Body:** none

**Test assertions:** Status `200`

---

### Disable the tier evaluation engine (kill switch)

**Collection:** `06 — Unleash Feature Flags → Kill Switch (Disable)`

| Field | Value |
|---|---|
| Method | `POST` |
| URL | `{{unleashUrl}}/api/admin/projects/default/features/tier.evaluation.enabled/environments/development/off` |
| Authorization | `{{unleashToken}}` |

**Body:** none

> This instantly halts all auto-tier-promotion without restarting the app. Re-enable it with the **Enable Flag (Dev)** request.

---

### List all flags

**Collection:** `06 — Unleash Feature Flags → List All Flags`

| Field | Value |
|---|---|
| Method | `GET` |
| URL | `{{unleashUrl}}/api/admin/features` |
| Authorization | `{{unleashToken}}` |

**Test assertions:** Status `200` · `features` is an array

---

### Check what flags the client SDK sees

**Collection:** `06 — Unleash Feature Flags → Client SDK Check`

| Field | Value |
|---|---|
| Method | `GET` |
| URL | `{{unleashUrl}}/api/client/features` |
| Authorization | `{{unleashToken}}` |

**Test assertions:** Status `200` · response includes `tier.evaluation.enabled`

> This is what the running Spring app sees — if a flag is missing here, the SDK will treat it as `false` (disabled by default).

---

## 11. Reset & Wipe Procedures

### Reset everything — full clean slate

```bash
# 1. Stop the app
# 2. Wipe PostgreSQL
docker exec -it projtest-postgres-1 \
  psql -U membership_user -d membershipdb \
  -c "TRUNCATE user_memberships, user_orders, users, tier_benefits, tier_criteria, membership_tiers, membership_plans RESTART IDENTITY CASCADE;"

# 3. Wipe Cassandra
docker exec -it projtest-cassandra-1 \
  cqlsh -e "DROP KEYSPACE IF EXISTS membership_ks;"

# 4. Wipe Kafka topics
docker exec -it projtest-kafka-1 \
  kafka-topics --bootstrap-server localhost:9092 --delete --topic orders.placed
docker exec -it projtest-kafka-1 \
  kafka-topics --bootstrap-server localhost:9092 --delete --topic memberships.changed

# 5. Restart the app — DataInitializer re-seeds on dev profile,
#    CassandraConfig recreates keyspace and tables,
#    KafkaConfig recreates topics
JAVA_HOME=/opt/homebrew/Cellar/openjdk@21/21.0.10/libexec/openjdk.jdk/Contents/Home \
  ./gradlew bootRun
```

### Reset only the cache (force all reads to go to PostgreSQL)

```bash
docker exec -it projtest-cassandra-1 \
  cqlsh -e "TRUNCATE membership_ks.active_membership_cache;"
```

### Reset only the audit log

```bash
docker exec -it projtest-cassandra-1 \
  cqlsh -e "TRUNCATE membership_ks.membership_audit_log;"
```

### Reset Kafka consumer offsets to replay all events

```bash
# Stop app first, then:
docker exec -it projtest-kafka-1 \
  kafka-consumer-groups --bootstrap-server localhost:9092 \
  --group membership-tier-eval --topic orders.placed \
  --reset-offsets --to-earliest --execute

docker exec -it projtest-kafka-1 \
  kafka-consumer-groups --bootstrap-server localhost:9092 \
  --group membership-audit --topic memberships.changed \
  --reset-offsets --to-earliest --execute
# Restart app — consumers will replay all messages
```

### Evict one user's cache without restarting

```bash
# Force cache miss for user 1 on next GET
docker exec -it projtest-cassandra-1 \
  cqlsh -e "DELETE FROM membership_ks.active_membership_cache WHERE user_id = 1;"
```

---

## 12. Load / Bulk Mock Data

### Create 20 users

```bash
for i in $(seq 1 20); do
  curl -s -X POST http://localhost:8080/api/v1/users \
    -H "Content-Type: application/json" \
    -d "{\"email\": \"user$i@loadtest.com\", \"name\": \"User $i\"}" \
    | jq '.data.id' &
done
wait
echo "20 users created"
```

### Subscribe all users 4–23 to monthly/silver (IDs 4–23 since seeder creates 1–3)

```bash
for userId in $(seq 4 23); do
  curl -s -X POST http://localhost:8080/api/v1/users/$userId/memberships \
    -H "Content-Type: application/json" \
    -d '{"planId": 1, "tierId": 1}' > /dev/null
  echo "Subscribed user $userId"
done
```

### Simulate heavy order activity to trigger tier promotions for users 4–13

```bash
for userId in $(seq 4 13); do
  for order in $(seq 1 10); do
    curl -s -X POST http://localhost:8080/api/v1/users/$userId/orders \
      -H "Content-Type: application/json" \
      -d "{\"orderAmount\": 60.00, \"description\": \"Bulk order $order\"}" > /dev/null
  done
  echo "Placed 10 orders for user $userId"
done
echo "Waiting for tier evaluation..."
sleep 5
```

### Verify tier promotions happened

```bash
docker exec -it projtest-postgres-1 \
  psql -U membership_user -d membershipdb -c \
  "SELECT u.name, mt.name AS tier, um.status
   FROM user_memberships um
   JOIN users u ON u.id = um.user_id
   JOIN membership_tiers mt ON mt.id = um.tier_id
   WHERE um.status = 'ACTIVE'
   ORDER BY mt.sort_order DESC, u.name;"
```

### Add cohort memberships via Cassandra for bulk testing

```bash
docker exec -it projtest-cassandra-1 cqlsh -e "
  USE membership_ks;
  INSERT INTO user_cohorts (user_id, cohort) VALUES (4, 'PREMIUM_CUSTOMER');
  INSERT INTO user_cohorts (user_id, cohort) VALUES (5, 'LOYAL');
  INSERT INTO user_cohorts (user_id, cohort) VALUES (6, 'PREMIUM_CUSTOMER');
  INSERT INTO user_cohorts (user_id, cohort) VALUES (6, 'LOYAL');
"
```

---

## 13. Health Checks

### App API health check

**Collection:** `07 — Health Checks → App Health (Plans Endpoint)`

| Field | Value |
|---|---|
| Method | `GET` |
| URL | `{{baseUrl}}/api/v1/membership/plans` |

**Test assertions:** Status `200` · `success` is `true`

---

### Unleash health check

**Collection:** `07 — Health Checks → Unleash Health`

| Field | Value |
|---|---|
| Method | `GET` |
| URL | `{{unleashUrl}}/health` |

**Test assertions:** Status `200` · `health` equals `"GOOD"`

---

### Infrastructure health checks (shell)

```bash
# PostgreSQL
docker exec -it projtest-postgres-1 pg_isready -U membership_user && echo "Postgres OK"

# Kafka
docker exec -it projtest-kafka-1 \
  kafka-broker-api-versions --bootstrap-server localhost:9092 > /dev/null && echo "Kafka OK"

# Cassandra
docker exec -it projtest-cassandra-1 \
  cqlsh -e "describe keyspaces" > /dev/null && echo "Cassandra OK"
```

### One-liner full stack health check

```bash
echo "Postgres:  $(docker exec projtest-postgres-1 pg_isready -U membership_user 2>&1)" && \
echo "Kafka:     $(docker exec projtest-kafka-1 kafka-topics --bootstrap-server localhost:9092 --list > /dev/null 2>&1 && echo 'accepting connections')" && \
echo "Cassandra: $(docker exec projtest-cassandra-1 cqlsh -e 'describe keyspaces' > /dev/null 2>&1 && echo 'accepting connections')" && \
echo "Unleash:   $(curl -s http://localhost:4242/health | jq -r '.health')" && \
echo "App:       $(curl -s http://localhost:8080/api/v1/membership/plans | jq -r 'if .success then "UP" else "DOWN" end')"
```

### Watch Kafka consumer lag (live — runs every 5 seconds)

```bash
watch -n 5 'docker exec projtest-kafka-1 \
  kafka-consumer-groups --bootstrap-server localhost:9092 \
  --describe --all-groups 2>/dev/null | grep -E "GROUP|TOPIC|membership"'
```

### Check Cassandra keyspace and table health

```bash
docker exec -it projtest-cassandra-1 cqlsh -e "
  USE membership_ks;
  DESCRIBE TABLES;
  SELECT COUNT(*) FROM active_membership_cache;
  SELECT COUNT(*) FROM membership_audit_log;
  SELECT COUNT(*) FROM user_cohorts;
"
```

---

## 14. Docker Operations

### Start all services

```bash
docker compose up -d
```

### Start specific services (e.g., only infra, not unleash)

```bash
docker compose up -d postgres zookeeper kafka cassandra
```

### Watch startup logs

```bash
docker compose logs -f
docker compose logs -f kafka cassandra   # just these two
```

### Check container status

```bash
docker compose ps
```

### Stop without wiping data

```bash
docker compose stop
```

### Stop and wipe all volumes (complete data reset)

```bash
docker compose down -v
```

### Restart a single service

```bash
docker compose restart kafka
docker compose restart cassandra
```

### Follow logs for a specific service

```bash
docker compose logs -f cassandra --tail 50
docker compose logs -f kafka --tail 50
```

### Check Cassandra is fully up (it takes ~60s to be ready)

```bash
until docker exec projtest-cassandra-1 cqlsh -e "describe keyspaces" > /dev/null 2>&1; do
  echo "Waiting for Cassandra..."
  sleep 5
done
echo "Cassandra is ready"
```

### Check Kafka is ready

```bash
until docker exec projtest-kafka-1 \
  kafka-topics --bootstrap-server localhost:9092 --list > /dev/null 2>&1; do
  echo "Waiting for Kafka..."
  sleep 3
done
echo "Kafka is ready"
```
