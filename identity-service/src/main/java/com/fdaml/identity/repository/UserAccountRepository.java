package com.fdaml.identity.repository;

import com.fdaml.identity.entity.UserAccount;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    Optional<UserAccount> findByUsername(String username);

    Optional<UserAccount> findByUserId(String userId);

    boolean existsByUsername(String username);
}
