package com.paylink.fees;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CommissionRepository extends JpaRepository<Commission, Long> {

    List<Commission> findByAgentIdOrderByCommissionIdDesc(Long agentId);
}
