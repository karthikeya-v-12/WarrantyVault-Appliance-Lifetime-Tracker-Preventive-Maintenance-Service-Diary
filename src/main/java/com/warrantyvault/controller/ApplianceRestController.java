package com.warrantyvault.controller;

import com.warrantyvault.dto.ApplianceRequest;
import com.warrantyvault.dto.ApplianceResponse;
import com.warrantyvault.dto.MaintenanceRequest;
import com.warrantyvault.dto.MaintenanceResponse;
import com.warrantyvault.dto.ReceiptExtractionResponse;
import com.warrantyvault.entity.WarrantyStatus;
import com.warrantyvault.security.CurrentUserProvider;
import com.warrantyvault.service.ApplianceService;
import com.warrantyvault.service.MaintenanceService;
import com.warrantyvault.service.ReceiptExtractionService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/appliances")
public class ApplianceRestController {

    private final CurrentUserProvider currentUserProvider;
    private final ApplianceService applianceService;
    private final MaintenanceService maintenanceService;
    private final ReceiptExtractionService receiptExtractionService;

    public ApplianceRestController(
            CurrentUserProvider currentUserProvider,
            ApplianceService applianceService,
            MaintenanceService maintenanceService,
            ReceiptExtractionService receiptExtractionService
    ) {
        this.currentUserProvider = currentUserProvider;
        this.applianceService = applianceService;
        this.maintenanceService = maintenanceService;
        this.receiptExtractionService = receiptExtractionService;
    }

    @GetMapping
    public List<ApplianceResponse> listAppliances(
            @RequestParam(value = "query", required = false) String query,
            @RequestParam(value = "status", required = false) String status
    ) {
        Long userId = currentUserProvider.getCurrentUserId();
        WarrantyStatus statusFilter = parseStatus(status);
        return applianceService.searchAppliances(userId, query, statusFilter);
    }

    @GetMapping("/{id}")
    public ApplianceResponse getAppliance(@PathVariable Long id) {
        Long userId = currentUserProvider.getCurrentUserId();
        return applianceService.getAppliance(userId, id);
    }

    @PostMapping
    public ResponseEntity<ApplianceResponse> createAppliance(@Valid @RequestBody ApplianceRequest request) {
        Long userId = currentUserProvider.getCurrentUserId();
        ApplianceResponse created = applianceService.createAppliance(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ApplianceResponse updateAppliance(
            @PathVariable Long id,
            @Valid @RequestBody ApplianceRequest request
    ) {
        Long userId = currentUserProvider.getCurrentUserId();
        return applianceService.updateAppliance(userId, id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteAppliance(@PathVariable Long id) {
        Long userId = currentUserProvider.getCurrentUserId();
        applianceService.deleteAppliance(userId, id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/maintenance")
    public List<MaintenanceResponse> listMaintenance(@PathVariable Long id) {
        Long userId = currentUserProvider.getCurrentUserId();
        return maintenanceService.getMaintenanceHistory(userId, id);
    }

    @PostMapping("/{id}/maintenance")
    public ResponseEntity<MaintenanceResponse> logMaintenance(
            @PathVariable Long id,
            @Valid @RequestBody MaintenanceRequest request
    ) {
        Long userId = currentUserProvider.getCurrentUserId();
        MaintenanceResponse created = maintenanceService.logMaintenance(userId, id, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/extract-receipt")
    public ReceiptExtractionResponse extractReceipt(
            @RequestParam(value = "receiptFile", required = false) MultipartFile receiptFile,
            @RequestParam(value = "rawInvoiceText", required = false) String rawInvoiceText
    ) {
        currentUserProvider.getCurrentUserId();
        return receiptExtractionService.extractReceipt(receiptFile, rawInvoiceText);
    }

    private WarrantyStatus parseStatus(String status) {
        if (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status.trim())) {
            return null;
        }
        return WarrantyStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
    }
}
