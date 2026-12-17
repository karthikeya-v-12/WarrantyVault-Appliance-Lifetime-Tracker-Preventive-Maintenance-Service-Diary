package com.warrantyvault.service;

import com.warrantyvault.dto.AlertResponse;
import com.warrantyvault.entity.Alert;
import com.warrantyvault.entity.AlertType;
import com.warrantyvault.entity.Appliance;
import com.warrantyvault.entity.WarrantyStatus;
import com.warrantyvault.exception.ResourceNotFoundException;
import com.warrantyvault.repository.AlertRepository;
import com.warrantyvault.repository.ApplianceRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AlertService {

    private static final int SERVICE_DUE_WINDOW_DAYS = 7;

    private final AlertRepository alertRepository;
    private final ApplianceRepository applianceRepository;
    private final WarrantyCalculator warrantyCalculator;

    public AlertService(
            AlertRepository alertRepository,
            ApplianceRepository applianceRepository,
            WarrantyCalculator warrantyCalculator
    ) {
        this.alertRepository = alertRepository;
        this.applianceRepository = applianceRepository;
        this.warrantyCalculator = warrantyCalculator;
    }

    @Transactional(readOnly = true)
    public List<AlertResponse> getAlertsForUser(Long userId) {
        List<Alert> alerts = alertRepository.findByUserIdOrderByAcknowledgedAscDueDateAscCreatedAtDesc(userId);
        List<AlertResponse> responses = new ArrayList<>();
        for (Alert alert : alerts) {
            responses.add(toResponse(alert));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public long getUnreadAlertCount(Long userId) {
        return alertRepository.countByUserIdAndAcknowledgedFalse(userId);
    }

    @Transactional
    public void acknowledgeAlert(Long userId, Long alertId) {
        Alert alert = alertRepository.findByIdAndUserId(alertId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Alert not found"));
        if (!alert.isAcknowledged()) {
            alert.setAcknowledged(true);
            alertRepository.save(alert);
        }
    }

    @Transactional
    public void acknowledgeAllAlerts(Long userId) {
        List<Alert> unreadAlerts = alertRepository.findByUserIdAndAcknowledgedFalse(userId);
        for (Alert alert : unreadAlerts) {
            alert.setAcknowledged(true);
        }
        alertRepository.saveAll(unreadAlerts);
    }

    @Transactional
    public void clearServiceDueAlertIfNotDue(Long userId, Long applianceId, LocalDate nextServiceDate, LocalDate today) {
        LocalDate threshold = today.plusDays(SERVICE_DUE_WINDOW_DAYS);
        if (nextServiceDate == null || nextServiceDate.isAfter(threshold)) {
            alertRepository.deleteByApplianceIdAndAlertTypeAndUserId(applianceId, AlertType.SERVICE_DUE, userId);
        }
    }

    @Transactional
    public SyncOutcome evaluateAndSyncAppliance(Appliance appliance, LocalDate today) {
        boolean statusUpdated = false;
        int alertsCreated = 0;

        WarrantyStatus computedStatus = warrantyCalculator.determineWarrantyStatus(appliance.getWarrantyExpiryDate(), today);
        if (computedStatus != appliance.getStatus()) {
            appliance.setStatus(computedStatus);
            applianceRepository.save(appliance);
            statusUpdated = true;
        }

        if (computedStatus == WarrantyStatus.EXPIRING_SOON) {
            boolean exists = alertRepository.existsByApplianceIdAndAlertType(appliance.getId(), AlertType.WARRANTY_EXPIRING);
            if (!exists) {
                long daysLeft = warrantyCalculator.calculateDaysRemaining(appliance.getWarrantyExpiryDate(), today);
                Alert alert = new Alert();
                alert.setUser(appliance.getUser());
                alert.setAppliance(appliance);
                alert.setAlertType(AlertType.WARRANTY_EXPIRING);
                alert.setTitle("Warranty expiring soon: " + appliance.getItemName());
                alert.setMessage(
                        appliance.getBrand() + " " + appliance.getItemName()
                                + " warranty expires on " + appliance.getWarrantyExpiryDate()
                                + " (" + daysLeft + " days remaining)."
                );
                alert.setDueDate(appliance.getWarrantyExpiryDate());
                alert.setAcknowledged(false);
                alertRepository.save(alert);
                alertsCreated = alertsCreated + 1;
            }
        }

        LocalDate nextServiceDate = appliance.getNextServiceDate();
        if (nextServiceDate != null) {
            LocalDate serviceThreshold = today.plusDays(SERVICE_DUE_WINDOW_DAYS);
            if (!nextServiceDate.isAfter(serviceThreshold)) {
                boolean exists = alertRepository.existsByApplianceIdAndAlertType(appliance.getId(), AlertType.SERVICE_DUE);
                if (!exists) {
                    Alert alert = new Alert();
                    alert.setUser(appliance.getUser());
                    alert.setAppliance(appliance);
                    alert.setAlertType(AlertType.SERVICE_DUE);
                    alert.setTitle("Preventive service due: " + appliance.getItemName());
                    alert.setMessage(
                            appliance.getBrand() + " " + appliance.getItemName()
                                    + " is scheduled for preventive maintenance on " + nextServiceDate + "."
                    );
                    alert.setDueDate(nextServiceDate);
                    alert.setAcknowledged(false);
                    alertRepository.save(alert);
                    alertsCreated = alertsCreated + 1;
                }
            }
        }

        return new SyncOutcome(statusUpdated, alertsCreated);
    }

    private AlertResponse toResponse(Alert alert) {
        return new AlertResponse(
                alert.getId(),
                alert.getAppliance().getId(),
                alert.getAppliance().getItemName(),
                alert.getAlertType(),
                alert.getTitle(),
                alert.getMessage(),
                alert.getDueDate(),
                alert.isAcknowledged(),
                alert.getCreatedAt()
        );
    }

    public record SyncOutcome(boolean statusUpdated, int alertsCreated) {
    }
}
