package com.fdaml.alert.repository;

import com.fdaml.alert.entity.AlertTransaction;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertTransactionRepository extends JpaRepository<AlertTransaction, Long> {

    List<AlertTransaction> findByAlertIdOrderByEventTimeAscIdAsc(Long alertId);
}
