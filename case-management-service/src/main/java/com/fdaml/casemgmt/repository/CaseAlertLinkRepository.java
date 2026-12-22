package com.fdaml.casemgmt.repository;

import com.fdaml.casemgmt.entity.CaseAlertLink;
import com.fdaml.casemgmt.entity.CaseStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CaseAlertLinkRepository extends JpaRepository<CaseAlertLink, Long> {

    List<CaseAlertLink> findByCaseRefOrderById(Long caseRef);

    @Query("""
            select c.caseId from CaseFile c, CaseAlertLink l
            where l.caseRef = c.id and l.alertId = :alertId and c.status <> :closed order by c.id""")
    List<String> findOpenCaseIds(String alertId, CaseStatus closed);
}
