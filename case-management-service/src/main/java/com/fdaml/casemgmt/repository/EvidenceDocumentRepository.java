package com.fdaml.casemgmt.repository;

import com.fdaml.casemgmt.entity.EvidenceDocument;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EvidenceDocumentRepository extends JpaRepository<EvidenceDocument, Long> {
    List<EvidenceDocument> findByCaseRefOrderById(Long caseRef);
    Optional<EvidenceDocument> findByIdAndCaseRef(Long id, Long caseRef);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from EvidenceDocument d where d.id = :id and d.caseRef = :caseRef")
    Optional<EvidenceDocument> lockByIdAndCaseRef(@Param("id") Long id, @Param("caseRef") Long caseRef);
}
