package com.fdaml.customerrisk.repository;

import com.fdaml.customerrisk.entity.CustomerProfile;
import com.fdaml.customerrisk.entity.RiskAssessment;
import java.util.List;
import org.springframework.data.repository.Repository;

/** Append and read only: assessments are never updated or deleted. */
public interface RiskAssessmentRepository extends Repository<RiskAssessment, Long> {

    RiskAssessment save(RiskAssessment assessment);

    List<RiskAssessment> findByCustomerOrderByAssessedAtDescIdDesc(CustomerProfile customer);
}
