package com.fdaml.audit.repository;

import com.fdaml.audit.entity.AuditEventRecord;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/**
 * Deliberately not a CrudRepository: there is no delete or bulk-update method to call by mistake.
 */
public interface AuditEventRepository extends Repository<AuditEventRecord, Long>,
        JpaSpecificationExecutor<AuditEventRecord> {

    AuditEventRecord save(AuditEventRecord record);

    boolean existsBySourceEventId(String sourceEventId);

    Optional<AuditEventRecord> findTopByOrderByIdDesc();

    @Query("select a from AuditEventRecord a order by a.id asc")
    Stream<AuditEventRecord> streamAllInChainOrder();

    long count();
}
