package com.warrantyvault.service;

import com.warrantyvault.dto.MaintenanceRequest;
import com.warrantyvault.dto.MaintenanceResponse;
import com.warrantyvault.entity.Appliance;
import com.warrantyvault.entity.MaintenanceRecord;
import com.warrantyvault.exception.ResourceNotFoundException;
import com.warrantyvault.repository.ApplianceRepository;
import com.warrantyvault.repository.MaintenanceRecordRepository;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MaintenanceService {

    private final MaintenanceRecordRepository maintenanceRecordRepository;
    private final ApplianceRepository applianceRepository;
    private final WarrantyCalculator warrantyCalculator;
    private final AlertService alertService;

    public MaintenanceService(
            MaintenanceRecordRepository maintenanceRecordRepository,
            ApplianceRepository applianceRepository,
            WarrantyCalculator warrantyCalculator,
            AlertService alertService
    ) {
        this.maintenanceRecordRepository = maintenanceRecordRepository;
        this.applianceRepository = applianceRepository;
        this.warrantyCalculator = warrantyCalculator;
        this.alertService = alertService;
    }

    @Transactional
    public MaintenanceResponse logMaintenance(Long userId, Long applianceId, MaintenanceRequest request) {
        Appliance appliance = applianceRepository.findByIdAndUserId(applianceId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Appliance not found"));

        MaintenanceRecord record = new MaintenanceRecord();
        record.setUser(appliance.getUser());
        record.setAppliance(appliance);
        record.setServiceDate(request.serviceDate());
        record.setCost(request.cost().setScale(2, RoundingMode.HALF_UP));
        record.setTechnician(request.technician().trim());
        if (request.notes() == null || request.notes().isBlank()) {
            record.setNotes(null);
        } else {
            record.setNotes(request.notes().trim());
        }

        MaintenanceRecord savedRecord = maintenanceRecordRepository.save(record);

        LocalDate latestServiceDate = findLatestServiceDate(userId, applianceId, request.serviceDate());
        LocalDate recalculatedNextService = warrantyCalculator.calculateNextServiceDate(
                latestServiceDate,
                appliance.getServiceIntervalDays()
        );
        appliance.setNextServiceDate(recalculatedNextService);
        applianceRepository.save(appliance);

        LocalDate today = LocalDate.now();
        alertService.clearServiceDueAlertIfNotDue(userId, applianceId, recalculatedNextService, today);
        alertService.evaluateAndSyncAppliance(appliance, today);

        return toResponse(savedRecord);
    }

    @Transactional(readOnly = true)
    public List<MaintenanceResponse> getMaintenanceHistory(Long userId, Long applianceId) {
        applianceRepository.findByIdAndUserId(applianceId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Appliance not found"));

        List<MaintenanceRecord> records = maintenanceRecordRepository
                .findByApplianceIdAndUserIdOrderByServiceDateDescIdDesc(applianceId, userId);
        List<MaintenanceResponse> responses = new ArrayList<>();
        for (MaintenanceRecord record : records) {
            responses.add(toResponse(record));
        }
        return responses;
    }

    private LocalDate findLatestServiceDate(Long userId, Long applianceId, LocalDate candidateDate) {
        List<MaintenanceRecord> records = maintenanceRecordRepository
                .findByApplianceIdAndUserIdOrderByServiceDateDescIdDesc(applianceId, userId);
        LocalDate latest = candidateDate;
        for (MaintenanceRecord existing : records) {
            if (existing.getServiceDate().isAfter(latest)) {
                latest = existing.getServiceDate();
            }
        }
        return latest;
    }

    private MaintenanceResponse toResponse(MaintenanceRecord record) {
        return new MaintenanceResponse(
                record.getId(),
                record.getAppliance().getId(),
                record.getServiceDate(),
                record.getCost(),
                record.getTechnician(),
                record.getNotes(),
                record.getCreatedAt()
        );
    }
}
