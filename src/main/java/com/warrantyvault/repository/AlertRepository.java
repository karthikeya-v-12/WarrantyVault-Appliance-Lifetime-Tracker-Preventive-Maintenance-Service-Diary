package com.warrantyvault.repository;

import com.warrantyvault.entity.Alert;
import com.warrantyvault.entity.AlertType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertRepository extends JpaRepository<Alert, Long> {

    @EntityGraph(attributePaths = {"appliance"})
    List<Alert> findByUserIdOrderByAcknowledgedAscDueDateAscCreatedAtDesc(Long userId);

    long countByUserIdAndAcknowledgedFalse(Long userId);

    Optional<Alert> findByIdAndUserId(Long id, Long userId);

    boolean existsByApplianceIdAndAlertType(Long applianceId, AlertType alertType);

    void deleteByApplianceIdAndAlertTypeAndUserId(Long applianceId, AlertType alertType, Long userId);

    List<Alert> findByUserIdAndAcknowledgedFalse(Long userId);
}
