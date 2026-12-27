package com.fdaml.casemgmt.repository;

import com.fdaml.casemgmt.dto.TaskReminder;
import com.fdaml.casemgmt.entity.CaseStatus;
import com.fdaml.casemgmt.entity.CaseTask;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CaseTaskRepository extends JpaRepository<CaseTask, Long> {
    List<CaseTask> findByCaseRefOrderByDueAtAscIdAsc(Long caseRef);

    Optional<CaseTask> findByIdAndCaseRef(Long id, Long caseRef);

    @Query("""
            select new com.fdaml.casemgmt.dto.TaskReminder(c.caseId, t.id, t.title, t.dueAt)
            from CaseTask t, CaseFile c
            where t.caseRef = c.id and c.ownerId = :owner and c.status <> :closed
              and t.completedAt is null and t.dueAt <= :now
            order by t.dueAt asc, t.id asc
            """)
    Page<TaskReminder> reminders(@Param("owner") String owner, @Param("closed") CaseStatus closed,
                                  @Param("now") Instant now, Pageable pageable);
}
