package com.warrantyvault.controller;

import com.warrantyvault.dto.ApplianceRequest;
import com.warrantyvault.dto.ApplianceResponse;
import com.warrantyvault.dto.DashboardStatsDto;
import com.warrantyvault.dto.ReceiptExtractionResponse;
import com.warrantyvault.dto.SchedulerRunResult;
import com.warrantyvault.entity.WarrantyStatus;
import com.warrantyvault.scheduler.WarrantyMaintenanceScheduler;
import com.warrantyvault.security.AuthenticatedUser;
import com.warrantyvault.security.CurrentUserProvider;
import com.warrantyvault.service.AlertService;
import com.warrantyvault.service.ApplianceService;
import com.warrantyvault.service.ReceiptExtractionService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class DashboardController {

    private final CurrentUserProvider currentUserProvider;
    private final ApplianceService applianceService;
    private final AlertService alertService;
    private final ReceiptExtractionService receiptExtractionService;
    private final WarrantyMaintenanceScheduler scheduler;

    public DashboardController(
            CurrentUserProvider currentUserProvider,
            ApplianceService applianceService,
            AlertService alertService,
            ReceiptExtractionService receiptExtractionService,
            WarrantyMaintenanceScheduler scheduler
    ) {
        this.currentUserProvider = currentUserProvider;
        this.applianceService = applianceService;
        this.alertService = alertService;
        this.receiptExtractionService = receiptExtractionService;
        this.scheduler = scheduler;
    }

    @GetMapping("/")
    public String root() {
        return "redirect:/dashboard";
    }

    @GetMapping("/dashboard")
    public String dashboard(
            @RequestParam(value = "query", required = false) String query,
            @RequestParam(value = "status", required = false) String status,
            Model model
    ) {
        AuthenticatedUser currentUser = currentUserProvider.getCurrentUser();
        populateDashboardModel(model, currentUser, query, status);

        if (!model.containsAttribute("applianceRequest")) {
            model.addAttribute("applianceRequest", ApplianceRequest.empty());
        }
        model.addAttribute("openFormPanel", false);
        return "dashboard";
    }

    @GetMapping("/dashboard/appliances-table")
    public String appliancesTableFragment(
            @RequestParam(value = "query", required = false) String query,
            @RequestParam(value = "status", required = false) String status,
            Model model
    ) {
        Long userId = currentUserProvider.getCurrentUserId();
        WarrantyStatus statusFilter = parseStatus(status);
        List<ApplianceResponse> appliances = applianceService.searchAppliances(userId, query, statusFilter);
        model.addAttribute("appliances", appliances);
        model.addAttribute("query", normalizeQuery(query));
        model.addAttribute("selectedStatus", normalizeStatusParam(status));
        return "fragments/appliances-table :: table";
    }

    @PostMapping("/dashboard/extract-receipt")
    public String extractReceipt(
            @RequestParam(value = "receiptFile", required = false) MultipartFile receiptFile,
            @RequestParam(value = "rawInvoiceText", required = false) String rawInvoiceText,
            Model model
    ) {
        ReceiptExtractionResponse extraction = receiptExtractionService.extractReceipt(receiptFile, rawInvoiceText);
        model.addAttribute("applianceRequest", ApplianceRequest.fromExtracted(extraction.data()));
        model.addAttribute("extractionSuccess", extraction.success());
        model.addAttribute("extractionFallback", extraction.fallbackUsed());
        model.addAttribute("extractionMessage", extraction.message());
        return "fragments/appliance-form :: form";
    }

    @PostMapping("/dashboard/appliances")
    public String createAppliance(
            @Valid @ModelAttribute("applianceRequest") ApplianceRequest applianceRequest,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes,
            Model model
    ) {
        AuthenticatedUser currentUser = currentUserProvider.getCurrentUser();
        if (bindingResult.hasErrors()) {
            populateDashboardModel(model, currentUser, "", "ALL");
            model.addAttribute("openFormPanel", true);
            return "dashboard";
        }

        ApplianceResponse created = applianceService.createAppliance(currentUser.getUserId(), applianceRequest);
        redirectAttributes.addFlashAttribute(
                "toastMessage",
                "Saved \"" + created.itemName() + "\" to your WarrantyVault."
        );
        return "redirect:/dashboard";
    }

    @PostMapping("/dashboard/run-check")
    public String runCheckNow(RedirectAttributes redirectAttributes) {
        Long userId = currentUserProvider.getCurrentUserId();
        SchedulerRunResult result = scheduler.runChecksForUser(userId);
        redirectAttributes.addFlashAttribute(
                "toastMessage",
                "Check complete: " + result.appliancesChecked() + " assets scanned, "
                        + result.statusesUpdated() + " statuses updated, "
                        + result.alertsCreated() + " new alerts created."
        );
        return "redirect:/dashboard";
    }

    @PostMapping("/dashboard/appliances/{id}/delete")
    public String deleteAppliance(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Long userId = currentUserProvider.getCurrentUserId();
        applianceService.deleteAppliance(userId, id);
        redirectAttributes.addFlashAttribute("toastMessage", "Appliance deleted from your vault.");
        return "redirect:/dashboard";
    }

    private void populateDashboardModel(Model model, AuthenticatedUser currentUser, String query, String status) {
        Long userId = currentUser.getUserId();
        WarrantyStatus statusFilter = parseStatus(status);
        DashboardStatsDto stats = applianceService.getDashboardStats(userId);
        List<ApplianceResponse> appliances = applianceService.searchAppliances(userId, query, statusFilter);
        long unreadAlertCount = alertService.getUnreadAlertCount(userId);

        model.addAttribute("currentUser", currentUser);
        model.addAttribute("unreadAlertCount", unreadAlertCount);
        model.addAttribute("stats", stats);
        model.addAttribute("appliances", appliances);
        model.addAttribute("query", normalizeQuery(query));
        model.addAttribute("selectedStatus", normalizeStatusParam(status));
        model.addAttribute("activeNav", "dashboard");
    }

    private WarrantyStatus parseStatus(String status) {
        if (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status.trim())) {
            return null;
        }
        try {
            return WarrantyStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private String normalizeQuery(String query) {
        if (query == null) {
            return "";
        }
        return query.trim();
    }

    private String normalizeStatusParam(String status) {
        WarrantyStatus parsed = parseStatus(status);
        if (parsed == null) {
            return "ALL";
        }
        return parsed.name();
    }
}
