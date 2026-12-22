package com.fdaml.transaction.repository;

import com.fdaml.transaction.entity.IngestionError;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

/** Quarantine is append-only: no update or delete methods. */
public interface IngestionErrorRepository extends Repository<IngestionError, Long> {

    IngestionError save(IngestionError error);

    Optional<IngestionError> findByErrorId(String errorId);

    Page<IngestionError> findAll(Pageable pageable);

    long count();
}
