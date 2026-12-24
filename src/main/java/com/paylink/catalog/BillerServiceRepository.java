package com.paylink.catalog;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BillerServiceRepository extends JpaRepository<BillerService, Long> {

    List<BillerService> findByBillerIdOrderByServiceIdAsc(Long billerId);

    Optional<BillerService> findByBillerIdAndName(Long billerId, String name);
}
