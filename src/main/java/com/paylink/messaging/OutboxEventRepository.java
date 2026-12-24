package com.paylink.messaging;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    /** SKIP LOCKED lets several instances work side by side without taking the same event. */
    @Query(value = "select * from outbox_events where published_at is null and next_attempt_at <= :now "
            + "order by outbox_id limit 100 for update skip locked", nativeQuery = true)
    List<OutboxEvent> findDueForUpdate(@Param("now") Instant now);
}
