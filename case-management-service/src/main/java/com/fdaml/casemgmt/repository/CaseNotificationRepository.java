package com.fdaml.casemgmt.repository;

import com.fdaml.casemgmt.entity.CaseNotification;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CaseNotificationRepository extends JpaRepository<CaseNotification, Long> {
    Page<CaseNotification> findByRecipientId(String recipientId, Pageable page);
    Optional<CaseNotification> findByIdAndRecipientId(Long id, String recipientId);
}
