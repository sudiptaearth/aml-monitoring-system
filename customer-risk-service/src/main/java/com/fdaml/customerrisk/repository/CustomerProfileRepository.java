package com.fdaml.customerrisk.repository;

import com.fdaml.customerrisk.entity.CustomerProfile;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface CustomerProfileRepository extends JpaRepository<CustomerProfile, Long>,
        JpaSpecificationExecutor<CustomerProfile> {

    Optional<CustomerProfile> findByCustomerId(String customerId);
}
