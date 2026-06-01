# System Design Rationale
### Why I built it this way — and what actually matters

---

## Priority Scale

Before anything else, here's how I rank every piece of this system. Not everything is equally important, and I want to be honest about that.

```
[P1] Non-negotiable — if this breaks, the product breaks
[P2] Important — gets painful at scale without it
[P3] Valuable — right call, but alternatives exist
[P4] Deliberate tradeoff — conscious choice with a known downside
[P5] Preference — could go either way, I chose one
```

| Component | Priority | One-line reason |
|---|---|---|
| PostgreSQL + transactions | P1 | Money and membership state must be ACID |
| Pessimistic row locking | P1 | Concurrent mutations on same user will happen |
| `@Version` optimistic lock | P1 | Safety net when lock assumptions break |
| Kafka for tier evaluation | P2 | Order placement cannot block on tier logic |
| Cassandra audit log | P2 | Append-only history at scale needs the right data model |
| Cassandra cache | P3 | Reduces DB reads per request — Redis would also work |
| Cassandra cohort engine | P3 | Multi-cohort per user is the real win here |
| Unleash feature flags | P3 | Cohort rules need a kill switch and gradual rollout |
| Strategy pattern (tier eval) | P3 | Makes adding new criteria safe |
| Kafka for audit pipeline | P4 | Correct but adds complexity — direct write would also work at this scale |
| Abstract factory | P5 | Keeps mapping in one place, alternative is inline mapping |

Read the rest of this with that table in mind. I'm not going to pretend the Cassandra cache was as important as the database locking. It wasn't.

---

## The Core Flows

### 1. Subscribe — the happy path

```
Client
  │
  POST /api/v1/users/{userId}/memberships
  │
  ▼
MembershipController
  │
  ▼
UserMembershipServiceImpl.subscribe()
  │
  ├──► membershipRepository.existsByUserIdAndStatus(userId, ACTIVE)
  │         │
  │         ├── true  → throw AlreadySubscribedException (409)
  │         │
  │         └── false → continue
  │
  ├──► userRepository.findById(userId)         [PostgreSQL]
  ├──► planRepository.findById(planId)         [PostgreSQL]
  ├──► tierRepository.findById(tierId)         [PostgreSQL]
  │
  ├──► entityFactory.newMembership(...)
  ├──► membershipRepository.save(membership)   [PostgreSQL COMMIT]
  │
  ├──► eventProducer.publish(MembershipChangedMessage)
  │         │
  │         └──► Kafka topic: memberships.changed
  │                   │
  │                   └──► MembershipAuditConsumer (async, separate thread)
  │                             └──► Cassandra: membership_audit_log INSERT
  │
  ├──► responseFactory.toMembershipResponse(membership)
  ├──► cacheService.put(userId, response, endDate)   [Cassandra: active_membership_cache]
  │
  └──► return 201 UserMembershipResponse
```

Two things worth noting: the Kafka publish and the Cassandra cache write both happen AFTER the PostgreSQL commit. If Cassandra is down at this moment, the subscription still succeeds — the user gets their membership. The cache just won't be warm on the first read.

---

### 2. Get Active Membership — cache hit vs miss

```
Client
  │
  GET /api/v1/users/{userId}/memberships
  │
  ▼
UserMembershipServiceImpl.getActiveMembership()
  │
  ├──► cacheService.get(userId)
  │         │
  │         ├── HIT ──────────────────────────────────► return 200 (Cassandra read only)
  │         │
  │         └── MISS
  │                │
  │                ▼
  │         membershipRepository.findActiveWithPlanAndTier(userId)
  │         (JOIN FETCH plan + tier + user — one SQL query, no N+1)
  │                │
  │                ├── not found → throw ResourceNotFoundException (404)
  │                │
  │                └── found
  │                       │
  │                       ├──► responseFactory.toMembershipResponse(membership)
  │                       ├──► cacheService.put(userId, response, endDate)
  │                       └──► return 200
```

The point of the cache is to keep the GET endpoint off PostgreSQL for the majority of reads. Most users aren't changing their membership minute to minute. This read is called on every authenticated request in most membership-gated systems — it needs to be cheap.

---

### 3. Order placed → Tier evaluation pipeline (Kafka)

This is the most important async flow in the system. The order placement API must not wait for tier evaluation.

```
Client
  │
  POST /api/v1/users/{userId}/orders
  │
  ▼
OrderServiceImpl.placeOrder()
  │
  ├──► userRepository.findById(userId)
  ├──► new UserOrder(user, amount, date, description)
  ├──► orderRepository.save(order)        [PostgreSQL COMMIT]
  │
  └──► orderEventProducer.publish(
            OrderPlacedMessage(userId, orderId, amount, Instant.now())
       )
            │
            └──► Kafka: orders.placed  (key = userId, so same user = same partition)
                      │
                      │   ← completely decoupled from HTTP request, returns 201 immediately
                      │
                      ▼
            TierEvaluationConsumer.onOrderPlaced()
                      │
                      ▼
            TierEvaluationServiceImpl.evaluateUserTier(userId)
                      │
                      ├──► tierRepository.findAllWithCriteriaOrderedByRank()   [PostgreSQL]
                      │    (all tiers loaded with criteria in one query)
                      │
                      ├──► for each tier (highest rank first):
                      │         TierEvaluationEngine.userQualifiesForTier(userId, tier)
                      │              │
                      │              ├──► unleash.isEnabled("tier.evaluation.enabled")
                      │              │         └── false → skip entire evaluation
                      │              │
                      │              └──► for each TierCriteria:
                      │                        strategy = strategies.get(criteria.type)
                      │                        │
                      │                        ├── ORDER_COUNT: orderRepo.countByUserIdSince()  [PG]
                      │                        ├── ORDER_VALUE: orderRepo.sumByUserIdSince()    [PG]
                      │                        └── COHORT:
                      │                              unleash.isEnabled("tier.cohort.premium_customer")
                      │                              cohortRepo.findByKeyUserIdAndKeyCohort()   [Cassandra]
                      │
                      └──► best qualifying tier found (highest sortOrder)
                                │
                                ├── same as current → no-op
                                │
                                └── different
                                       │
                                       ▼
                              UserMembershipService.applyAutoTierChange(userId, tierId)
                                       │
                                       ├──► findActiveByUserIdForUpdate()  [PESSIMISTIC LOCK]
                                       ├──► membership.setTier(newTier)
                                       ├──► cacheService.evict(userId)     [Cassandra]
                                       ├──► eventProducer.publish(...)     [Kafka: memberships.changed]
                                       ├──► cacheService.put(...)          [Cassandra]
                                       └──► COMMIT
```

The partition key on `orders.placed` is `userId.toString()`. This is not accidental — all order events for a given user land on the same Kafka partition, which means a single consumer thread processes them in order. Two rapid orders from the same user trigger two tier evaluations sequentially, not concurrently. This matters because tier evaluation reads order counts — if both evaluations ran in parallel, they'd both read the same counts and make the same decision, which is fine for correctness but wasteful.

---

### 4. Membership change → Audit pipeline (Kafka)

Every write to a membership (subscribe, plan change, tier change, cancel) follows this same tail:

```
UserMembershipServiceImpl (any write method)
  │
  └──► MembershipEventProducer.publish(
            MembershipChangedMessage(
                userId, previousPlanId, newPlanId,
                previousTierId, newTierId,
                changeType, notes,
                occurredAt = Instant.now(),
                eventId = UUID.randomUUID()   ← idempotency key
            )
       )
            │
            └──► Kafka: memberships.changed
                      │
                      ▼
            MembershipAuditConsumer.onMembershipChanged()
                      │
                      ▼
            MembershipAuditLogRepository.save(
                new MembershipAuditLog(
                    userId, occurredAt, eventId,   ← PRIMARY KEY in Cassandra
                    changeType, prevPlanId, newPlanId,
                    prevTierId, newTierId, notes
                )
            )
            [Cassandra: membership_audit_log]
```

The `eventId` UUID is the critical detail here. Kafka delivers at-least-once — the same message can arrive twice if the consumer crashes after processing but before committing its offset. If the audit consumer writes the same `MembershipAuditLog` twice, the primary key is `(user_id, occurred_at, event_id)`. Both writes use the same UUID — Cassandra upserts are idempotent, so the second write just overwrites the first row with identical data. No duplicate audit records. This is exactly why I generate the UUID in the producer (at publish time) rather than in the consumer.

---

### 5. Write operation with locking

This applies to subscribe, changeBillingPlan, changeTier, cancel, applyAutoTierChange.

```
Incoming request (or Kafka consumer thread) for userId=42
                    │
                    ▼
          ┌─────────────────────────────────────────────────────┐
          │  BEGIN TRANSACTION                                   │
          │                                                      │
          │  SELECT * FROM user_memberships                      │
          │  WHERE user_id = 42 AND status = 'ACTIVE'           │
          │  FOR UPDATE                        ◄── acquires      │
          │         │                             row-level lock │
          │         │  ← other transactions trying to lock       │
          │         │    the SAME row BLOCK HERE until commit    │
          │         │                                            │
          │         ▼                                            │
          │  [business logic: validate, mutate]                  │
          │                                                      │
          │  UPDATE user_memberships SET ...                     │
          │  WHERE id = ? AND version = ?  ◄── @Version check   │
          │         │                                            │
          │         ├── version matches → proceed                │
          │         └── version mismatch → OptimisticLock ex    │
          │                                                      │
          │  COMMIT                         ◄── lock released    │
          └─────────────────────────────────────────────────────┘
```

Two concurrent requests for the same user (say, a user double-tapping the cancel button):

```
Thread A (request 1)               Thread B (request 2)
────────────────────               ────────────────────
SELECT ... FOR UPDATE              SELECT ... FOR UPDATE
[ACQUIRES LOCK]                    [BLOCKED — waiting]
membership.status = ACTIVE
setStatus(CANCELLED)
COMMIT
[LOCK RELEASED]
                                   [UNBLOCKED]
                                   SELECT ... FOR UPDATE
                                   [membership.status = CANCELLED]
                                   findActiveForUpdate → empty
                                   throw ResourceNotFoundException
                                   → 404 to client
```

Thread B doesn't corrupt anything. It sees the correct post-commit state and returns a clean error. This is the behavior you want — not a race condition where both cancel operations "succeed."

---

## Why Cassandra — the actual reasons

I use Cassandra for three things, and the reason is different for each.

### Cassandra for audit history

The access pattern for audit logs is always the same: "give me all events for user X, newest first." That's it. Never "give me all events between date A and B across all users." Never "count events by change type." Just: fetch by user, sorted by time descending.

This is the access pattern Cassandra was designed for. If I partition by `user_id` and cluster descending by `occurred_at`, Cassandra physically stores the data in that order on disk. Reads are a single partition lookup — no index scans, no sort passes. In PostgreSQL, this would require an index on `(user_id, occurred_at)`, which works fine at small scale but index maintenance overhead grows with write volume. Audit logs are write-heavy by definition.

The other thing about audit logs: they are **append-only**. No updates, no deletes (at least not in normal operation). Cassandra's LSM-tree storage is optimized for write-heavy append workloads — it buffers writes in memory and flushes to sorted SSTables. PostgreSQL's B-tree storage requires finding the insertion point in the index for every write, which is slower for pure append scenarios.

I'm not going to pretend the difference is night and day at the scale this service will start at. At 10,000 users it probably doesn't matter. The reason I'm making this call is that it's architecturally correct — the data model and access pattern align with Cassandra's strengths, so I use Cassandra.

### Cassandra for active membership cache

The cache is the most debatable Cassandra use here. Redis would be faster — Redis is in-memory, Cassandra reads involve disk I/O. So why not Redis?

I already have Cassandra in the stack. Redis would be a sixth operational component (PostgreSQL, Kafka, Zookeeper, Cassandra, Unleash, and then Redis). Every additional component is:
- Something that can go down
- Something that needs monitoring
- Something that needs memory tuning
- Something the team needs oncall knowledge for
- Cost

Cassandra's TTL feature (`INSERT ... USING TTL <seconds>`) does exactly what I need: the cache entry automatically disappears when the membership expires. I set the TTL to `(endDate - now - 60 seconds)` — a 60-second buffer for clock drift between the app server and Cassandra. The cache never serves a stale "active" membership.

The TTL is set once at insert time, via `CassandraTemplate.insert(entry, InsertOptions.builder().ttl(duration).build())`. This is Cassandra-native. No expiry background thread, no scheduled cleanup job, no Redis keyspace notification to subscribe to. It just works.

The known tradeoff: Cassandra reads are slower than Redis reads. If sub-millisecond cache latency is a requirement, switch to Redis. For this system, Cassandra cache reads (single partition point lookup, no secondary index) are fast enough — single-digit milliseconds.

### Cassandra for the cohort engine

This one has a concrete technical reason beyond "it fits."

The original design stored the user's cohort as an enum column on the `User` entity:
```java
@Column
@Enumerated(EnumType.STRING)
private UserCohort cohort; // REGULAR, LOYAL, PREMIUM_CUSTOMER
```

Two problems with this:

**One cohort per user.** An enum column is a single value. In practice, a user can belong to multiple cohorts simultaneously. A user who has been a member for 3 years and spends heavily is both `LOYAL` and `PREMIUM_CUSTOMER`. The only way to handle this with a PostgreSQL column is a `Set<UserCohort>` backed by a join table — at which point you have a junction table with the same schema as my Cassandra `user_cohorts` table, just in PostgreSQL.

**Schema-coupled cohort creation.** Adding a new cohort type to the enum requires: a code change, a migration to alter the PostgreSQL enum type, a deploy. With Cassandra, adding a user to a new cohort is an `INSERT INTO user_cohorts (user_id, cohort) VALUES (42, 'EARLY_ADOPTER')`. Zero downtime, zero schema change.

The Cassandra data model:
```
Partition key: user_id
Clustering:    cohort
```

Lookup by `(user_id, cohort)` — "is user 42 in the PREMIUM_CUSTOMER cohort?" — is a single partition lookup plus a clustering key filter. This is O(1) in Cassandra's data model. No index needed. Lookup by `user_id` alone — "give me all cohorts for user 42" — reads the entire partition. Also efficient since all cohorts for a user are physically co-located.

---

## Why Kafka — specifically these two flows

I want to be precise about what Kafka is solving, because "we use Kafka" without a reason is meaningless.

### Problem 1: Order placement blocks on tier evaluation

Without Kafka, the `placeOrder` method calls `evaluateUserTier` directly. That evaluation hits PostgreSQL for order counts, hits Cassandra for cohort membership, hits Unleash for flag state. In the best case this is 10-20ms extra per order. In the worst case (Cassandra slow, Unleash timing out), it's 2-3 seconds or a timeout that rolls back the order.

The user placed an order. The order processing should complete independently of whether we correctly classify their tier. These are not the same concern. Kafka makes the decoupling explicit and durable — the tier evaluation message persists in the topic regardless of what happens to the application.

### Problem 2: @Async is not durable

I could have used Spring's `@Async` to run tier evaluation on a separate thread pool. It would solve the latency problem. It doesn't solve the durability problem. If the JVM crashes between placing the order and completing tier evaluation, the async task is gone. Kafka persists the message to disk — a consumer restart replays from the last committed offset. No lost evaluations.

### Problem 3: Audit writes should not fail membership operations

The membership service writes to PostgreSQL. It should not care whether Cassandra is healthy for the audit write. Kafka decouples this completely: the service publishes the event, returns to the caller, and moves on. The audit consumer deals with Cassandra separately. If Cassandra is down for 10 minutes, the audit consumer's offset lags behind — and when Cassandra recovers, the consumer catches up. No audit records are lost, and membership operations were never affected.

### Why the partition key is userId

Both Kafka producers use `userId.toString()` as the message key. Kafka routes messages to partitions using a hash of the key. Same key always goes to the same partition.

Why this matters: a partition is consumed by exactly one consumer thread in a consumer group at a time. If user 42 places three orders in quick succession, all three `OrderPlacedMessage` events land on the same partition and are processed sequentially by the same thread. Tier evaluations for user 42 are serialized. This is important because tier evaluation reads order counts — if two evaluations ran in parallel, they'd both query the same data and both arrive at the same conclusion, which is fine, but it's wasted work. Serial processing eliminates this.

---

## Why NOT Redis

The question I expect: "why not Redis for the cache? Redis is the standard choice."

It is. Redis would be faster (pure in-memory). Spring's `@Cacheable` abstraction integrates with Redis cleanly. There are good reasons to use it.

Here's why I didn't:

**Already have Cassandra.** Cassandra is in the stack for audit logs and the cohort engine. Cassandra natively supports row-level TTL, which is all I need from a cache. Bringing Redis in means a 6th service (PostgreSQL, Kafka, Zookeeper, Cassandra, Unleash). Every service is operational burden.

**Cassandra TTL is semantically correct here.** The cache entry should expire when the membership expires. I set `TTL = endDate - now - 60s`. Cassandra handles the expiry natively — no scheduled job, no keyspace notification listener, no explicit delete. The data model is correct: when the membership is valid, the cache row exists. When it expires, the row is gone.

**The latency difference doesn't matter at this scale.** Cassandra point reads (single partition, no secondary index) are consistently low single-digit milliseconds. If the service is handling millions of requests per second and single-digit milliseconds is too slow, Redis is the right call. At the scale this starts at, Cassandra is fine.

I'd switch to Redis if: (a) the cache read latency became measurable in profiling, or (b) the team already operates Redis for another reason and adding this workload is free.

---

## Locks and Concurrency — where, why, and deliberately why not

I want to explain not just where I use locks but where I explicitly chose not to.

### Why locks at all — the specific failure without them

Take `subscribe`. The logic is:
1. Check that the user has no active membership
2. Create a new membership

Without a lock, thread A and thread B can both pass step 1 simultaneously (both see no active membership), then both execute step 2, creating two active memberships for the same user. The database has no constraint preventing this because the uniqueness check is done in application code, not via a database unique constraint.

A unique constraint on `(user_id, status='ACTIVE')` is partial and most databases don't support that natively. The pessimistic lock solves it correctly: only one transaction can hold the lock per row, so the check-and-create is atomic.

### Pessimistic locking — where I use it

```
findActiveByUserIdForUpdate()  ← SELECT ... FOR UPDATE

Used in:
  subscribe          → first checks non-existence, then inserts
  changeBillingPlan  → reads current plan, asserts difference, updates
  changeTier         → reads current tier, asserts difference, updates
  cancel             → reads membership, marks CANCELLED
  applyAutoTierChange → reads current tier, compares, updates if different
```

All of these follow the same pattern: read the current state, make a decision based on it, write a new state. Without a lock between read and write, the decision can be based on stale state. The lock ensures the read and write are atomic from the perspective of concurrent requests.

**Lock scope:** Row-level, not table-level. Only the specific `UserMembership` row for the specific `userId` is locked. Concurrent writes for different users are not affected at all.

**Lock hold time:** Short. The lock is held for the duration of one Spring `@Transactional` method — typically a handful of SQL queries plus some in-memory computation. No external HTTP calls, no Kafka publishes, no Cassandra operations happen inside the lock boundary. The Kafka publish and Cassandra cache write happen after the PostgreSQL transaction commits (after the lock is released). This is deliberate — holding a lock while doing I/O to external systems is how deadlocks and timeouts happen.

### Optimistic locking — the @Version field

```java
@Version
private Long version;
```

This is a secondary defense. When Hibernate executes an UPDATE, it adds `WHERE id = ? AND version = ?` to the query. If the version doesn't match (meaning someone else updated the row between our read and our write), Hibernate throws `OptimisticLockException`.

In the normal write path, this never fires — the pessimistic lock prevents any concurrent modification. But the `@Version` check catches edge cases: a stale Hibernate session from an old connection, an admin bypass that updates directly by primary key, a future developer adding a write path that forgets to use `findActiveByUserIdForUpdate`. The `@Version` is a safety net that makes the entity self-defending regardless of how it's accessed.

### Where I deliberately don't lock

**`getActiveMembership`** — read-only, no lock. Reads don't race with each other. Applying `FOR UPDATE` to reads would create a write bottleneck on reads, which is exactly backwards.

**`MembershipCatalogService`** — plans and tiers are reference data. They're set up at startup and rarely change. No lock needed.

**`evaluateAllActiveMembers` (the scheduled job outer loop)** — the job reads all active memberships to get user IDs. This is a read — no lock on the outer loop. Each individual `applyAutoTierChange` call internally uses `findActiveByUserIdForUpdate`. The batch job doesn't hold a lock across the entire batch — it takes and releases one lock per user, one at a time. If it held a single lock for the whole batch, every incoming user request would block for the duration of the batch job. That would be a disaster.

**No distributed lock (no Redis/Redisson)** — some systems use a distributed lock service (like Redisson on top of Redis) to prevent concurrent writes across multiple application nodes. I don't, for two reasons:

1. The PostgreSQL row lock IS a distributed lock. `SELECT ... FOR UPDATE` is enforced at the database level, which is shared across all application nodes. Two app nodes locking the same row coordinate through PostgreSQL — the database serializes them. No separate lock service needed.

2. A Redis-based distributed lock adds a failure mode: if Redis is unavailable, write operations either fail (can't acquire lock) or succeed without a lock (unsafe fallback). PostgreSQL-based locking has no such failure mode — if you can't reach PostgreSQL, the entire operation fails anyway, which is the correct behavior.

---

## The Tier Evaluation Decision Tree

```
evaluateUserTier(userId) called
          │
          ▼
unleash.isEnabled("tier.evaluation.enabled")
          │
     false│                    true
          │                      │
          ▼                      ▼
       return              load all tiers with criteria
                           sorted by sortOrder DESC
                           [PLATINUM, GOLD, SILVER]
                                  │
                          for each tier:
                                  │
                    ┌─────────────▼─────────────┐
                    │   userQualifiesForTier()   │
                    │                           │
                    │  requireAllCriteria=false  │
                    │  → anyMatch(criteria)      │
                    │                           │
                    │  requireAllCriteria=true   │
                    │  → allMatch(criteria)      │
                    └─────────────┬─────────────┘
                                  │
                    for each criterion:
                                  │
                    ┌─────────────▼─────────────────────────────┐
                    │  strategy = strategies.get(criteria.type)  │
                    │                                           │
                    │  ORDER_COUNT                              │
                    │    count = orderRepo.countSince(userId,   │
                    │              since=now-periodDays)        │
                    │    return count >= threshold              │
                    │                                           │
                    │  ORDER_VALUE                              │
                    │    total = orderRepo.sumSince(userId,     │
                    │              since=now-periodDays)        │
                    │    return total >= threshold              │
                    │                                           │
                    │  COHORT                                   │
                    │    unleash.isEnabled(                     │
                    │      "tier.cohort." + cohort, userId)     │
                    │    cohortRepo.findByUserIdAndCohort()     │
                    │    return present                         │
                    └───────────────────────────────────────────┘
                                  │
                    max qualifying tier (highest sortOrder)
                                  │
                          ┌───────┴───────┐
                          │               │
                     same tier       different tier
                          │               │
                        no-op       applyAutoTierChange()
                                         │
                                    [PESSIMISTIC LOCK]
                                    update tier in PG
                                    evict Cassandra cache
                                    publish Kafka event
                                    re-cache
```

---

## Cassandra Schema — why these specific key designs

### membership_audit_log

```
PRIMARY KEY (user_id, occurred_at DESC, event_id DESC)
```

- `user_id` as partition: all events for a user are on one node. Query by user = one partition read.
- `occurred_at DESC` as first clustering: results come back newest-first without a sort pass.
- `event_id` as second clustering: prevents timestamp collisions from overwriting each other, and enables Kafka idempotent redelivery (same UUID = same row = idempotent overwrite).

### active_membership_cache

```
PRIMARY KEY (user_id)
```

Simple. One row per user. TTL set at insert time. No clustering needed because there's only one active membership per user at any time. The TTL handles cleanup — when the membership period ends, the row expires automatically.

### user_cohorts

```
PRIMARY KEY (user_id, cohort)
```

- `user_id` as partition: all cohorts for a user are co-located.
- `cohort` as clustering: enables efficient single-cohort lookup — `findByKeyUserIdAndKeyCohort(userId, "PREMIUM_CUSTOMER")` is a partition lookup + exact clustering key match. This is the query that runs inside `CohortStrategy.evaluate()` — it needs to be fast because it runs during every tier evaluation.

---

## What I'd change at 10x scale

Being honest about where the current design starts to strain:

**Cassandra cache → Redis:** At very high GET throughput, Cassandra cache latency (disk-backed) becomes a bottleneck. Redis (in-memory) is the right upgrade. The `MembershipCacheService` interface isolates this — only `get`, `put`, `evict` methods. Swapping the implementation is one class change.

**Kafka partitions:** Currently 3 partitions per topic. At 3 partitions, tier evaluation scales to 3 parallel consumer threads. Add more partitions if throughput requires it — no code change.

**`evaluateAllActiveMembers` batch job:** Right now it queries all active memberships and evaluates them serially. At 1M active users, this scheduled job runs for a long time. Replace it with a cursor-based paginated approach or partition the job by user ID range.

**Read replicas:** PostgreSQL read replicas for `getActiveMembership` cache misses and `MembershipCatalogService`. Currently all reads and writes go to the primary. Add `@Transactional(readOnly = true)` routing to a replica connection pool.

**Outbox pattern for Kafka publishes:** Currently the Kafka publish happens after PostgreSQL commit but is not transactional with PostgreSQL. If the JVM crashes between commit and Kafka publish, the audit event is lost and the Cassandra cache is never populated. The transactional outbox pattern (write the event to a PostgreSQL table inside the same transaction, poll and publish) eliminates this. At the current scale, this edge case is acceptable.
