package com.fdaml.casemgmt.repository;

import com.fdaml.casemgmt.entity.InvestigationNote;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvestigationNoteRepository extends JpaRepository<InvestigationNote, Long> {

    List<InvestigationNote> findByCaseRefOrderById(Long caseRef);
}
