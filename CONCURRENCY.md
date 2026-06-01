# Concurrency & Async Handling

A complete walkthrough of every concurrency decision in this service — what's implemented, where it lives, why it's there, and what the trade-offs are.

---

## Overview

This service handles concurrent membership mutations, event-driven tier evaluation, and cache invalidation across three data stores (PostgreSQL, Kafka, Cassandra). The concurrency model is intentionally **database-centric**, not JVM-centric. No `synchronized` blocks, no `ReentrantLock`, no `AtomicReference` — all coordination happens at the storage layer where it's durable and survives process restarts.

| Concern | Mechanism | Where |
|---|---|---|
| Concurrent writes to same membership | `@Lock(PESSIMISTIC_WRITE)` | `UserMembershipRepository` |
| Lost-update prevention | `@Version` (optimistic) | `UserMembership` entity |
| Read performance | `@Transactional(readOnly = true)` | All read methods |
| Async tier evaluation | Kafka `@KafkaListener` | `TierEvaluationConsumer` |
| Periodic bulk evaluation | `@Scheduled` | `TierEvaluationServiceImpl` |
| Cache coherence | Manual evict-on-write | `MembershipCacheService` |
| Audit durability | Kafka consumer → Cassandra | `MembershipAuditConsumer` |

---

## 1. Pessimistic Locking — the primary guard

### Where

```
UserMembershipRepository.java
  → findActiveByUserIdForUpdate(Long userId)

UserMembershipServiceImpl.java
  → findActiveForUpdate(Long userId)   [called by all write methods]
```

### How

```java
// Repository
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("SELECT m FROM UserMembership m WHERE m.user.id = :userId AND m.status = 'ACTIVE'")
Optional<UserMembership> findActiveByUserIdForUpdate(Long userId);

// Service — every write method calls this before touching the entity
private UserMembership findActiveForUpdate(Long userId) {
    return membershipRepository.findActiveByUserIdForUpdate(userId)
        .orElseThrow(() -> new MembershipNotFoundException(userId));
}
```

### What it does

Translates to a PostgreSQL `SELECT ... FOR UPDATE`. The moment this query returns, the row is locked. Any other transaction trying `SELECT ... FOR UPDATE` on the same row parks and waits. The lock releases when the current transaction commits or rolls back.

### Why pessimistic and not optimistic only

A membership change involves:
1. Read current state
2. Validate (is status ACTIVE? is this a different plan?)
3. Mutate entity
4. Write + publish Kafka event

The window between read and write is non-trivial — validation logic runs in the middle. If two requests race (user double-clicks subscribe, or the Kafka consumer and an API call fire simultaneously), one of them needs to wait, not fail and retry. Pessimistic locking gives a hard wait; optimistic locking would throw `OptimisticLockException` and require the caller to retry — worse UX for a user-facing operation.

### What it protects

| Scenario | Without lock | With lock |
|---|---|---|
| Two subscribe requests fire at once | Both read `no active membership`, both insert → two active memberships | Second request waits, reads `ACTIVE`, returns 409 |
| Kafka tier eval + API plan change racing | Plan change writes stale tier, tier eval writes stale plan | One wins the lock, second reads updated state |
| Cancel + auto-renewal racing | Both read ACTIVE, cancel wins, renewal still commits → zombie membership | Loser waits, reads CANCELLED, skips |

### Lock scope

The lock is held **only for the duration of the database transaction** — it is released the moment `@Transactional` commits. No lock is held during Kafka publish. Kafka publish is fire-and-forget after the DB commit:

```
[DB transaction opens]
  SELECT ... FOR UPDATE  ← lock acquired
  validate
  UPDATE user_memberships ← lock held
[DB transaction commits]  ← lock released
[Kafka publish]           ← outside transaction, no lock
```

This is intentional. Holding a DB lock while doing I/O to a broker is a deadlock risk and a latency disaster.

---

## 2. Optimistic Locking — the backstop

### Where

```
UserMembership.java
  → @Version private Long version;
```

### How

```java
@Entity
public class UserMembership extends BaseEntity {
    @Version
    private Long version;
    // ...
}
```

JPA automatically includes `version` in every `UPDATE` statement as a `WHERE version = :current`. If the version has changed since the entity was read, the update affects 0 rows and JPA throws `OptimisticLockException`.

### Why it's here alongside pessimistic locking

Two layers of protection for different failure modes:

- **Pessimistic** handles concurrent API requests and Kafka consumer conflicts — the normal case
- **Optimistic** is the backstop for anything that bypasses the pessimistic query (a direct JPA `save()` call, a bug that reads without locking, a future code path added without using `findActiveForUpdate`)

The `version` column also serves as an audit signal — you can look at the version counter in `user_memberships` and know exactly how many times a membership was modified.

### `@Version` does NOT prevent reads

Reads are never blocked. Only concurrent writes to the same row are caught. Two threads can read the same version simultaneously — only the second write will fail.

---

## 3. Transaction Isolation

### Class-level defaults

| Service | Class annotation | Effect |
|---|---|---|
| `UserMembershipServiceImpl` | `@Transactional` | All methods default to REQUIRED propagation, READ_COMMITTED isolation |
| `MembershipCatalogServiceImpl` | `@Transactional(readOnly = true)` | All catalog reads are read-only transactions |
| `UserServiceImpl` | `@Transactional(readOnly = true)` | All user reads are read-only, create overrides |
| `TierEvaluationServiceImpl` | No class-level | Each method annotated individually |
| `OrderServiceImpl` | No class-level | `record()` method annotated individually |

### Method-level overrides

```java
// UserMembershipServiceImpl
@Transactional(readOnly = true)
public UserMembershipResponse getActiveMembership(Long userId) { ... }

// TierEvaluationServiceImpl
@Transactional
public void evaluateUserTier(Long userId) { ... }

@Scheduled(cron = "...")
@Transactional(readOnly = true)
public void evaluateAllActiveMembers() { ... }
```

### Why `readOnly = true` matters

`readOnly = true` tells:
1. **PostgreSQL JDBC driver**: Skip flushing the persistence context before query (no dirty checks)
2. **Hibernate**: Skip dirty checking and version validation for loaded entities
3. **HikariCP**: Optionally route to a read replica (if configured)
4. **Connection**: Set `autocommit = true` hint, allowing some optimizations

For `evaluateAllActiveMembers()` which loads every active membership in the system on a cron schedule, `readOnly = true` means Hibernate doesn't track changes to any of those entities — critical for memory and CPU at scale.

### Default isolation level

PostgreSQL default is `READ COMMITTED`. This service doesn't override it because:
- Pessimistic locking (`SELECT ... FOR UPDATE`) already provides the serialization guarantees needed for write paths
- Read paths don't need to see a snapshot from transaction start — reading the latest committed data is correct for membership display
- `REPEATABLE READ` or `SERIALIZABLE` would add overhead without benefit given the explicit locking strategy

---

## 4. Kafka — Async Tier Evaluation

### Why Kafka instead of `@Async`

The previous version used `@Async` + `AsyncConfig` thread pool. That was removed for these reasons:

| `@Async` | Kafka |
|---|---|
| Lost if the process crashes mid-evaluation | Message stays in topic, re-consumed on restart |
| No retry on failure | Consumer can seek back and retry |
| No visibility into what's queued | Consumer lag is observable |
| Thread pool exhaustion under load | Partition-based backpressure |
| Can't replay historical events | `--reset-offsets --to-earliest` replays everything |

Kafka gives durability. If the app crashes while evaluating a tier change triggered by an order, the `orders.placed` message is still unacknowledged in the consumer group. On restart, evaluation picks up from where it left off.

### Flow

```
POST /users/{id}/orders
  │
  ▼
OrderServiceImpl.record()
  │  @Transactional
  │  1. Save UserOrder to PostgreSQL
  │  2. Publish OrderPlacedMessage to orders.placed
  │     (key = userId, for partition locality)
  │
  ▼  [DB transaction commits]

Kafka topic: orders.placed  [3 partitions]
  │
  ▼
TierEvaluationConsumer.onOrderPlaced()   [group: membership-tier-eval]
  │  @KafkaListener
  │  1. Extract userId from message
  │  2. Call TierEvaluationServiceImpl.evaluateUserTier(userId)
  │     @Transactional — opens new transaction
  │       a. Load all tiers with criteria (eager)
  │       b. Run strategy evaluation (OrderCount, OrderValue, Cohort)
  │       c. If best tier ≠ current tier → call UserMembershipServiceImpl.applyAutoTierChange()
  │             → acquires PESSIMISTIC_WRITE lock
  │             → updates tier
  │             → evicts cache
  │             → publishes MembershipChangedMessage to memberships.changed
  │
  ▼  [Kafka auto-commits offset after successful processing]

Kafka topic: memberships.changed  [3 partitions]
  │
  ▼
MembershipAuditConsumer.onMembershipChanged()   [group: membership-audit]
  │  @KafkaListener
  │  1. Build MembershipAuditLog from message
  │  2. Write to Cassandra membership_audit_log
  │     (idempotent: eventId UUID as clustering key — duplicate writes are harmless)
```

### Two consumer groups — two independent pipelines

`orders.placed` has one consumer group (`membership-tier-eval`). `memberships.changed` has one consumer group (`membership-audit`). They are completely independent:

- Audit consumer lagging doesn't block tier evaluation
- Tier evaluation crashing doesn't affect audit writes
- Each can be reset, replayed, or scaled independently

### Partition locality

Both producers key messages by `userId.toString()`. Kafka hashes the key to assign a partition. All events for the same user land on the same partition, which means they are consumed **in order**. This matters: if user 1 subscribes then immediately places an order, the tier evaluation message will never arrive before the subscription message for the same user.

### 3 partitions — what it means for concurrency

With 3 partitions and 1 consumer instance:
- 3 partition threads are assigned to the single consumer
- Events for different users on different partitions process concurrently
- Events for the same user (same partition) process sequentially

If a second instance of the app starts, Kafka rebalances: each instance gets some partitions. Now different users' events can process on different machines simultaneously. PostgreSQL pessimistic locking handles the rare case where two instances race on the same user.

---

## 5. Scheduled Bulk Evaluation

### Where

```java
// TierEvaluationServiceImpl
@Scheduled(cron = "${membership.tier.evaluation.cron}")   // default: 0 0 * * * * (hourly)
@Transactional(readOnly = true)
public void evaluateAllActiveMembers() {
    List<MembershipTier> tiers = tierRepository.findAllWithCriteriaOrderedByRank();
    membershipRepository.findAllActive().stream()
        .map(UserMembership::getUser)
        .map(BaseEntity::getId)
        .forEach(userId -> evaluateUserTierWithTiers(userId, tiers));
}
```

### Why both Kafka-triggered and scheduled?

| Trigger | What it catches |
|---|---|
| Kafka (per order) | Tier changes immediately after an order crosses a threshold |
| Scheduled (hourly) | Tier changes from time-based criteria, or catches missed Kafka events |

The scheduled job is the safety net. If the Kafka consumer was down for 30 minutes, the hourly job catches everyone up. It also handles criteria that aren't order-event-triggered (e.g., time-based membership anniversaries).

### Thread safety of the scheduled job

Spring's default `TaskScheduler` runs `@Scheduled` methods on a single-threaded pool. This means:
- The hourly evaluation never overlaps with itself
- But it does run concurrently with Kafka consumer threads and API threads

The scheduled job uses `@Transactional(readOnly = true)` for the outer read, then `evaluateUserTierWithTiers()` opens a new `@Transactional` write transaction per user via `applyAutoTierChange()`. Each user's write transaction acquires the pessimistic lock independently — so the scheduled job and a concurrent API request for the same user will serialize correctly at the DB level.

---

## 6. Cache Coherence — Evict on Write

### Where

```
MembershipCacheService.java
  → get(Long userId)    → Cassandra read
  → put(Long userId, response, endDate)   → Cassandra write with TTL
  → evict(Long userId)  → Cassandra delete
```

### Pattern

Every write method in `UserMembershipServiceImpl` evicts the cache before or after the write:

```java
public UserMembershipResponse subscribe(Long userId, SubscribeRequest request) {
    // ... pessimistic lock, create, save
    cacheService.evict(userId);           // ← evict stale entry
    eventProducer.publish(...);
    return responseFactory.toResponse(membership);
}

public UserMembershipResponse getActiveMembership(Long userId) {
    return cacheService.get(userId)
        .orElseGet(() -> {
            UserMembership m = membershipRepository.findActiveByUserId(userId)
                .orElseThrow(() -> new MembershipNotFoundException(userId));
            UserMembershipResponse response = responseFactory.toResponse(m);
            cacheService.put(userId, response, m.getEndDate());   // ← populate cache
            return response;
        });
}
```

### TTL-based expiry

Cache entries are inserted with `USING TTL` via Cassandra's native TTL:

```java
long ttlSeconds = ChronoUnit.SECONDS.between(Instant.now(), endDate.atZone(ZoneOffset.UTC).toInstant())
                  - membershipCacheTtlBufferSeconds;   // subtract buffer (default 60s)
cassandraTemplate.insert(entry, InsertOptions.builder().ttl(Duration.ofSeconds(ttlSeconds)).build());
```

The TTL buffer ensures the cache entry expires slightly before the membership itself does, so the next read after expiry goes to PostgreSQL and gets the correct (possibly expired/renewed) membership rather than serving a stale cache hit at renewal time.

### Why not Spring `@Cacheable`

`@Cacheable` works cleanly when the cache store is Redis. Here the cache is Cassandra, which requires custom TTL insertion via `CassandraTemplate` — Spring's `@Cacheable` abstraction doesn't expose the TTL insertion API cleanly. Manual cache management gives full control over TTL calculation and avoids cache entries that outlive their memberships.

### Race condition: evict then read

There is a theoretical race:

```
Thread A: writes membership → evicts cache
Thread B: immediately calls getActiveMembership → cache miss → reads from DB
Thread A: (still within same millisecond range)
```

This is acceptable — thread B gets the freshest data from PostgreSQL. The cache is a performance optimization, not a source of truth. Missing the cache is always safe.

---

## 7. Audit Idempotency

### Where

```
MembershipChangedMessage.java
  → UUID eventId   (generated at publish time)

MembershipAuditConsumer.java
  → builds MembershipAuditLog using message.eventId() as clustering key

MembershipAuditLog.java (Cassandra entity)
  → composite key: (userId, occurredAt, eventId)
```

### How it protects against duplicate writes

Cassandra `INSERT` is an upsert — inserting the same primary key twice is idempotent. If the audit consumer processes the same Kafka message twice (Kafka at-least-once delivery guarantee), the second write hits the same `(userId, occurredAt, eventId)` primary key and overwrites with identical data. No duplicate audit log entries.

The `eventId` is a `UUID` generated by the publisher before writing to Kafka. The same UUID rides inside the Kafka message payload and becomes the Cassandra clustering key. This means idempotency is end-to-end: from Kafka publish through Cassandra write.

---

## 8. What Was Removed and Why

### `AsyncConfig.java` — removed

The original code had a `ThreadPoolTaskExecutor` bean with a fixed thread pool for `@Async` tier evaluation. Removed because:
- `@Async` is fire-and-forget with no durability — a crash loses the evaluation work
- Thread pool exhaustion under load causes `TaskRejectedException` with no retry
- Kafka provides all of this better: durable, observable, backpressure via consumer lag

### `DistributedLockService` (Redis-based) — removed

The original code used Redis `SETNX` for distributed locking. Removed because:
- Redis was an additional infrastructure dependency
- PostgreSQL `SELECT ... FOR UPDATE` provides equivalent serialization with zero additional infra
- Redis lock TTL creates subtle failure modes (lock expires while transaction is still running)
- Cassandra (already in the stack) can serve the cache role Redis was playing

### `@EnableAsync` — removed from `MembershipApplication`

With no `@Async` methods in the codebase, `@EnableAsync` served no purpose.

---

## Concurrency Decision Map

```
User request arrives at controller
│
├─── Read path (GET /memberships)
│      │
│      ├── Check Cassandra cache  ──── HIT ──→ return immediately
│      │                                        (no DB, no lock)
│      └── Cache MISS
│             │
│             └── @Transactional(readOnly=true)
│                   SELECT from PostgreSQL
│                   Put in Cassandra (TTL)
│                   return
│
└─── Write path (POST/PATCH/DELETE /memberships)
       │
       └── @Transactional
             SELECT ... FOR UPDATE   ← PESSIMISTIC_WRITE lock acquired
             Validate state
             Mutate entity
             Save to PostgreSQL
             evict Cassandra cache
             [transaction commits]  ← lock released
             Publish to Kafka       ← outside transaction


Order placed → Kafka → TierEvaluationConsumer
│
└── evaluateUserTier(userId)
      @Transactional
        Load tiers
        Run strategies (OrderCount, OrderValue, Cohort + Unleash)
        If promotion needed:
          → applyAutoTierChange()
              SELECT ... FOR UPDATE  ← same lock, serializes with API writes
              Update tier
              evict cache
              Publish MembershipChangedMessage
        [transaction commits]


MembershipChangedMessage → Kafka → MembershipAuditConsumer
│
└── Build MembershipAuditLog (UUID eventId as clustering key)
      INSERT into Cassandra   ← idempotent upsert
```

---

## Summary

| What | Why | Trade-off accepted |
|---|---|---|
| Pessimistic lock on writes | Hard serialization, no retry complexity | Lower write throughput on same user (acceptable — one membership per user) |
| `@Version` on entity | Defense in depth against bypassed locks | Adds a column and version check on every UPDATE |
| `readOnly=true` on reads | Hibernate dirty-check skip, faster queries | None — pure upside for read-only operations |
| Kafka for tier eval | Durable async, observable, replayable | Added infrastructure complexity vs simple @Async |
| Manual Cassandra cache | TTL control, no Redis dependency | More code than @Cacheable, must evict manually |
| Audit idempotency via UUID | Safe at-least-once delivery from Kafka | UUID generation on every membership change |
| No distributed lock | Less infrastructure, no TTL expiry bugs | Relies on DB correctness — correct here because writes are short transactions |
