package com.fdaml.alert.repository;

import com.fdaml.alert.entity.AlertEvidence;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertEvidenceRepository extends JpaRepository<AlertEvidence, Long> {

    Optional<AlertEvidence> findByMatchId(String matchId);

    List<AlertEvidence> findByAlertIdOrderByWindowEndDescIdDesc(Long alertId);
}
