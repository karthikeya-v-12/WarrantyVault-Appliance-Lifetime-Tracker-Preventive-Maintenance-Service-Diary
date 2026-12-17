package com.warrantyvault.scheduler;

import com.warrantyvault.dto.SchedulerRunResult;
import com.warrantyvault.entity.Appliance;
import com.warrantyvault.repository.ApplianceRepository;
import com.warrantyvault.service.AlertService;
import com.warrantyvault.service.AlertService.SyncOutcome;
import java.time.LocalDate;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class WarrantyMaintenanceScheduler {

    private static final Logger log = LoggerFactory.getLogger(WarrantyMaintenanceScheduler.class);

    private final ApplianceRepository applianceRepository;
    private final AlertService alertService;

    public WarrantyMaintenanceScheduler(ApplianceRepository applianceRepository, AlertService alertService) {
        this.applianceRepository = applianceRepository;
        this.alertService = alertService;
    }

    @Scheduled(cron = "${warrantyvault.scheduler.daily-cron:0 0 6 * * *}")
    @Transactional
    public void runDailyChecks() {
        SchedulerRunResult result = evaluateAppliances(applianceRepository.findAll());
        log.info(
                "Daily warranty and service check finished: checked={}, statusesUpdated={}, alertsCreated={}",
                result.appliancesChecked(),
                result.statusesUpdated(),
                result.alertsCreated()
        );
    }

    @Transactional
    public SchedulerRunResult runChecksForUser(Long userId) {
        List<Appliance> userAppliances = applianceRepository.findByUserIdOrderByWarrantyExpiryDateAscIdDesc(userId);
        return evaluateAppliances(userAppliances);
    }

    private SchedulerRunResult evaluateAppliances(List<Appliance> appliances) {
        LocalDate today = LocalDate.now();
        int checked = 0;
        int statusesUpdated = 0;
        int alertsCreated = 0;

        for (Appliance appliance : appliances) {
            checked = checked + 1;
            SyncOutcome outcome = alertService.evaluateAndSyncAppliance(appliance, today);
            if (outcome.statusUpdated()) {
                statusesUpdated = statusesUpdated + 1;
            }
            alertsCreated = alertsCreated + outcome.alertsCreated();
        }

        return new SchedulerRunResult(checked, statusesUpdated, alertsCreated);
    }
}
