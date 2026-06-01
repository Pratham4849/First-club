package com.membership.common.outbox;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** Data access for the outbox table, used by OutboxPublisherService to poll and mark events. */
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    /**
     * Returns all unpublished events ordered by creation time for FIFO dispatch.
     *
     * @return pending events in insertion order
     */
    @Query("SELECT e FROM OutboxEvent e WHERE e.published = false ORDER BY e.createdAt ASC")
    List<OutboxEvent> findPendingOrderedByCreatedAt();

    /**
     * Atomically marks a single event as published using a CAS update (WHERE published = false).
     * Returns 0 if another instance already published the event.
     *
     * @param id  event to mark
     * @param now timestamp to record as publishedAt
     * @return 1 if updated, 0 if the event was already published
     */
    @Transactional
    @Modifying
    @Query("UPDATE OutboxEvent e SET e.published = true, e.publishedAt = :now WHERE e.id = :id AND e.published = false")
    int markPublished(Long id, LocalDateTime now);
}
