package com.paylink.catalog;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BillerRepository extends JpaRepository<Biller, Long> {

    Optional<Biller> findByCode(String code);

    Optional<Biller> findByName(String name);

    List<Biller> findByStatus(ActiveStatus status);
}
