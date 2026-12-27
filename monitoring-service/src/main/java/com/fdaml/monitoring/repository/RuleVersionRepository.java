package com.fdaml.monitoring.repository;

import com.fdaml.monitoring.entity.RuleStatus;
import com.fdaml.monitoring.entity.RuleVersion;
import com.fdaml.monitoring.entity.RuleType;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface RuleVersionRepository extends JpaRepository<RuleVersion, Long> {

    @Query("select v from RuleVersion v join fetch v.rule where v.status in :statuses order by v.rule.ruleCode, v.ruleVersion")
    List<RuleVersion> findByStatusIn(Collection<RuleStatus> statuses);

    @Query("select v from RuleVersion v join fetch v.rule order by v.rule.ruleCode, v.ruleVersion desc")
    List<RuleVersion> findAllWithRule();

    @Query("select v from RuleVersion v join fetch v.rule r where r.ruleType = :type and v.status = :status order by v.id")
    List<RuleVersion> findTemplates(RuleType type, RuleStatus status, org.springframework.data.domain.Pageable pageable);

    @Query("select v from RuleVersion v join fetch v.rule r where r.ruleCode = :code and v.ruleVersion = :version")
    Optional<RuleVersion> findVersion(String code, int version);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from RuleVersion v join fetch v.rule r where r.ruleCode = :ruleCode order by v.ruleVersion desc")
    List<RuleVersion> findAndLockByRuleCode(String ruleCode);
}
