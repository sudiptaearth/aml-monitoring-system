package com.fdaml.alert.repository;

import com.fdaml.alert.entity.AlertAction;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertActionRepository extends JpaRepository<AlertAction, Long> {

    List<AlertAction> findByAlertIdOrderById(Long alertId);
}
