package com.paylink.fraud;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface FraudBlockRepository extends JpaRepository<FraudBlock, Long> {

    Optional<FraudBlock> findByUserId(Long userId);
}
