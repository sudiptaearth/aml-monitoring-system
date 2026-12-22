package com.fdaml.transaction.repository;

import com.fdaml.transaction.entity.IdempotencyRecord;
import java.util.Optional;
import org.springframework.data.repository.Repository;

public interface IdempotencyRecordRepository extends Repository<IdempotencyRecord, Long> {

    IdempotencyRecord save(IdempotencyRecord record);

    Optional<IdempotencyRecord> findByIdempotencyKey(String idempotencyKey);
}
