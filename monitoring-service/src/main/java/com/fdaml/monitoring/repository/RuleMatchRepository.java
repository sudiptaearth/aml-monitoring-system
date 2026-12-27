package com.fdaml.monitoring.repository;

import com.fdaml.monitoring.entity.RuleMatch;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RuleMatchRepository extends JpaRepository<RuleMatch, Long> {

    List<RuleMatch> findByTransactionIdOrderById(String transactionId);

    List<RuleMatch> findByTransactionIdAndPublishedAtIsNullOrderById(String transactionId);
}
