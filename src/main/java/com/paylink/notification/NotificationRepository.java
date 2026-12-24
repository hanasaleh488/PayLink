package com.paylink.notification;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    boolean existsByEventIdAndChannel(String eventId, String channel);

    List<Notification> findTop100ByUserIdOrderByNotificationIdDesc(Long userId);

    List<Notification> findByPaymentReferenceOrderByNotificationIdAsc(String paymentReference);

    @Query(value = "select * from notifications where status = 'PENDING' and next_attempt_at <= :now "
            + "order by notification_id limit 100 for update skip locked", nativeQuery = true)
    List<Notification> findDueForUpdate(@Param("now") Instant now);
}
