package com.paylink.fees;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface FeeRuleRepository extends JpaRepository<FeeRule, Long> {

    List<FeeRule> findByServiceIdOrderByFeeRuleIdAsc(Long serviceId);
}
