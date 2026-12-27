package com.fdaml.casemgmt.repository;

import com.fdaml.casemgmt.entity.CaseFile;
import com.fdaml.casemgmt.entity.CaseStatus;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface CaseFileRepository extends JpaRepository<CaseFile, Long>, JpaSpecificationExecutor<CaseFile> {

    Optional<CaseFile> findByCaseId(String caseId);

    Optional<CaseFile> findByCreatedByAndIdempotencyKey(String createdBy, String idempotencyKey);

    long countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(Instant from, Instant to);

    long countByStatusNotAndCreatedAtGreaterThanEqual(CaseStatus status, Instant from);

    long countByStatusNotAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(CaseStatus status, Instant from, Instant to);

    long countByStatusNotAndCreatedAtLessThan(CaseStatus status, Instant to);
}
