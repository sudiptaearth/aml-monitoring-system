package com.fdaml.identity.repository;

import com.fdaml.identity.entity.UserSession;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserSessionRepository extends JpaRepository<UserSession, Long> {

    Optional<UserSession> findBySessionId(String sessionId);

    java.util.List<UserSession> findByUserAndRevokedAtIsNull(com.fdaml.identity.entity.UserAccount user);
}
