package com.paylink.accounts;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TopUpRepository extends JpaRepository<TopUp, Long> {

    Optional<TopUp> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);
}
