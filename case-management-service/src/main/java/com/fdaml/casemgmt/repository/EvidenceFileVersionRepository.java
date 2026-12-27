package com.fdaml.casemgmt.repository;

import com.fdaml.casemgmt.entity.EvidenceFileVersion;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvidenceFileVersionRepository extends JpaRepository<EvidenceFileVersion, Long> {
    List<EvidenceFileVersion> findByDocumentRefOrderByVersionNumberAsc(Long documentRef);
    Optional<EvidenceFileVersion> findByDocumentRefAndVersionNumber(Long documentRef, int versionNumber);
    Optional<EvidenceFileVersion> findTopByDocumentRefOrderByVersionNumberDesc(Long documentRef);
}
