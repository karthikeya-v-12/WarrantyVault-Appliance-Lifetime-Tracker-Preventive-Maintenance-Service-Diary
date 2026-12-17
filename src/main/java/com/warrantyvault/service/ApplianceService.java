package com.warrantyvault.service;

import com.warrantyvault.dto.ApplianceRequest;
import com.warrantyvault.dto.ApplianceResponse;
import com.warrantyvault.dto.DashboardStatsDto;
import com.warrantyvault.entity.Appliance;
import com.warrantyvault.entity.MaintenanceRecord;
import com.warrantyvault.entity.User;
import com.warrantyvault.entity.WarrantyStatus;
import com.warrantyvault.exception.ResourceNotFoundException;
import com.warrantyvault.exception.UnauthorizedException;
import com.warrantyvault.repository.ApplianceRepository;
import com.warrantyvault.repository.MaintenanceRecordRepository;
import com.warrantyvault.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApplianceService {

    private final ApplianceRepository applianceRepository;
    private final MaintenanceRecordRepository maintenanceRecordRepository;
    private final UserRepository userRepository;
    private final WarrantyCalculator warrantyCalculator;
    private final AlertService alertService;

    public ApplianceService(
            ApplianceRepository applianceRepository,
            MaintenanceRecordRepository maintenanceRecordRepository,
            UserRepository userRepository,
            WarrantyCalculator warrantyCalculator,
            AlertService alertService
    ) {
        this.applianceRepository = applianceRepository;
        this.maintenanceRecordRepository = maintenanceRecordRepository;
        this.userRepository = userRepository;
        this.warrantyCalculator = warrantyCalculator;
        this.alertService = alertService;
    }

    @Transactional
    public ApplianceResponse createAppliance(Long userId, ApplianceRequest request) {
        User owner = userRepository.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("User account not found"));

        LocalDate today = LocalDate.now();
        LocalDate expiryDate = warrantyCalculator.calculateWarrantyExpiryDate(
                request.purchaseDate(),
                request.warrantyMonths()
        );
        WarrantyStatus status = warrantyCalculator.determineWarrantyStatus(expiryDate, today);
        LocalDate nextServiceDate = warrantyCalculator.calculateNextServiceDate(
                request.purchaseDate(),
                request.serviceIntervalDays()
        );

        Appliance appliance = new Appliance();
        appliance.setUser(owner);
        applyFields(appliance, request, expiryDate, status, nextServiceDate);

        Appliance saved = applianceRepository.save(appliance);
        alertService.evaluateAndSyncAppliance(saved, today);
        return toResponse(saved, today);
    }

    @Transactional
    public ApplianceResponse updateAppliance(Long userId, Long applianceId, ApplianceRequest request) {
        Appliance appliance = applianceRepository.findByIdAndUserId(applianceId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Appliance not found"));

        LocalDate today = LocalDate.now();
        LocalDate expiryDate = warrantyCalculator.calculateWarrantyExpiryDate(
                request.purchaseDate(),
                request.warrantyMonths()
        );
        WarrantyStatus status = warrantyCalculator.determineWarrantyStatus(expiryDate, today);

        LocalDate serviceAnchor = resolveServiceAnchorDate(userId, applianceId, request.purchaseDate());
        LocalDate nextServiceDate = warrantyCalculator.calculateNextServiceDate(
                serviceAnchor,
                request.serviceIntervalDays()
        );

        applyFields(appliance, request, expiryDate, status, nextServiceDate);
        Appliance saved = applianceRepository.save(appliance);

        alertService.clearServiceDueAlertIfNotDue(userId, applianceId, nextServiceDate, today);
        alertService.evaluateAndSyncAppliance(saved, today);
        return toResponse(saved, today);
    }

    @Transactional
    public void deleteAppliance(Long userId, Long applianceId) {
        Appliance appliance = applianceRepository.findByIdAndUserId(applianceId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Appliance not found"));
        applianceRepository.delete(appliance);
    }

    @Transactional(readOnly = true)
    public ApplianceResponse getAppliance(Long userId, Long applianceId) {
        Appliance appliance = applianceRepository.findByIdAndUserId(applianceId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Appliance not found"));
        return toResponse(appliance, LocalDate.now());
    }

    @Transactional(readOnly = true)
    public ApplianceRequest getApplianceAsRequest(Long userId, Long applianceId) {
        Appliance appliance = applianceRepository.findByIdAndUserId(applianceId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Appliance not found"));

        String serial = appliance.getSerialNumber();
        if (serial == null) {
            serial = "";
        }
        String notes = appliance.getNotes();
        if (notes == null) {
            notes = "";
        }
        return new ApplianceRequest(
                appliance.getItemName(),
                appliance.getBrand(),
                appliance.getCategory(),
                serial,
                appliance.getPurchaseDate(),
                appliance.getPurchasePrice(),
                appliance.getWarrantyMonths(),
                appliance.getServiceIntervalDays(),
                notes
        );
    }

    @Transactional(readOnly = true)
    public List<ApplianceResponse> searchAppliances(Long userId, String query, WarrantyStatus statusFilter) {
        String pattern = "%";
        if (query != null && !query.isBlank()) {
            pattern = "%" + query.trim().toLowerCase(Locale.ROOT) + "%";
        }
        List<Appliance> appliances = applianceRepository.searchByUserIdAndFilters(userId, statusFilter, pattern);
        LocalDate today = LocalDate.now();
        List<ApplianceResponse> responses = new ArrayList<>();
        for (Appliance appliance : appliances) {
            responses.add(toResponse(appliance, today));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public DashboardStatsDto getDashboardStats(Long userId) {
        List<Appliance> appliances = applianceRepository.findByUserIdOrderByWarrantyExpiryDateAscIdDesc(userId);
        long totalAssets = appliances.size();
        long activeCount = 0;
        long expiringSoonCount = 0;
        long expiredCount = 0;
        BigDecimal totalValue = BigDecimal.ZERO;

        for (Appliance appliance : appliances) {
            if (appliance.getStatus() == WarrantyStatus.ACTIVE) {
                activeCount = activeCount + 1;
            } else if (appliance.getStatus() == WarrantyStatus.EXPIRING_SOON) {
                expiringSoonCount = expiringSoonCount + 1;
            } else if (appliance.getStatus() == WarrantyStatus.EXPIRED) {
                expiredCount = expiredCount + 1;
            }
            if (appliance.getPurchasePrice() != null) {
                totalValue = totalValue.add(appliance.getPurchasePrice());
            }
        }

        return new DashboardStatsDto(
                totalAssets,
                activeCount,
                expiringSoonCount,
                expiredCount,
                totalValue.setScale(2, RoundingMode.HALF_UP)
        );
    }

    private LocalDate resolveServiceAnchorDate(Long userId, Long applianceId, LocalDate purchaseDate) {
        List<MaintenanceRecord> records = maintenanceRecordRepository
                .findByApplianceIdAndUserIdOrderByServiceDateDescIdDesc(applianceId, userId);
        if (records.isEmpty()) {
            return purchaseDate;
        }
        return records.get(0).getServiceDate();
    }

    private void applyFields(
            Appliance appliance,
            ApplianceRequest request,
            LocalDate expiryDate,
            WarrantyStatus status,
            LocalDate nextServiceDate
    ) {
        appliance.setItemName(request.itemName().trim());
        appliance.setBrand(request.brand().trim());
        appliance.setCategory(request.category().trim());
        if (request.serialNumber() == null || request.serialNumber().isBlank()) {
            appliance.setSerialNumber(null);
        } else {
            appliance.setSerialNumber(request.serialNumber().trim());
        }
        appliance.setPurchaseDate(request.purchaseDate());
        appliance.setPurchasePrice(request.purchasePrice().setScale(2, RoundingMode.HALF_UP));
        appliance.setWarrantyMonths(request.warrantyMonths());
        appliance.setWarrantyExpiryDate(expiryDate);
        appliance.setServiceIntervalDays(request.serviceIntervalDays());
        appliance.setNextServiceDate(nextServiceDate);
        appliance.setStatus(status);
        if (request.notes() == null || request.notes().isBlank()) {
            appliance.setNotes(null);
        } else {
            appliance.setNotes(request.notes().trim());
        }
    }

    private ApplianceResponse toResponse(Appliance appliance, LocalDate today) {
        long daysRemaining = warrantyCalculator.calculateDaysRemaining(appliance.getWarrantyExpiryDate(), today);
        int progressPercent = warrantyCalculator.calculateWarrantyProgressPercent(
                appliance.getPurchaseDate(),
                appliance.getWarrantyExpiryDate(),
                today
        );
        return new ApplianceResponse(
                appliance.getId(),
                appliance.getItemName(),
                appliance.getBrand(),
                appliance.getCategory(),
                appliance.getSerialNumber(),
                appliance.getPurchaseDate(),
                appliance.getPurchasePrice(),
                appliance.getWarrantyMonths(),
                appliance.getWarrantyExpiryDate(),
                appliance.getServiceIntervalDays(),
                appliance.getNextServiceDate(),
                appliance.getStatus(),
                appliance.getNotes(),
                daysRemaining,
                progressPercent,
                appliance.getCreatedAt(),
                appliance.getUpdatedAt()
        );
    }
}
