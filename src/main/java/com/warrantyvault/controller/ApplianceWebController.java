package com.warrantyvault.controller;

import com.warrantyvault.dto.ApplianceRequest;
import com.warrantyvault.dto.ApplianceResponse;
import com.warrantyvault.dto.MaintenanceRequest;
import com.warrantyvault.dto.MaintenanceResponse;
import com.warrantyvault.security.AuthenticatedUser;
import com.warrantyvault.security.CurrentUserProvider;
import com.warrantyvault.service.AlertService;
import com.warrantyvault.service.ApplianceService;
import com.warrantyvault.service.MaintenanceService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ApplianceWebController {

    private final CurrentUserProvider currentUserProvider;
    private final ApplianceService applianceService;
    private final MaintenanceService maintenanceService;
    private final AlertService alertService;

    public ApplianceWebController(
            CurrentUserProvider currentUserProvider,
            ApplianceService applianceService,
            MaintenanceService maintenanceService,
            AlertService alertService
    ) {
        this.currentUserProvider = currentUserProvider;
        this.applianceService = applianceService;
        this.maintenanceService = maintenanceService;
        this.alertService = alertService;
    }

    @GetMapping("/appliances/{id}")
    public String applianceDetail(@PathVariable Long id, Model model) {
        AuthenticatedUser currentUser = currentUserProvider.getCurrentUser();
        Long userId = currentUser.getUserId();

        ApplianceResponse appliance = applianceService.getAppliance(userId, id);
        List<MaintenanceResponse> history = maintenanceService.getMaintenanceHistory(userId, id);

        model.addAttribute("currentUser", currentUser);
        model.addAttribute("unreadAlertCount", alertService.getUnreadAlertCount(userId));
        model.addAttribute("appliance", appliance);
        model.addAttribute("maintenanceHistory", history);
        model.addAttribute("activeNav", "dashboard");

        if (!model.containsAttribute("applianceRequest")) {
            model.addAttribute("applianceRequest", applianceService.getApplianceAsRequest(userId, id));
        }
        if (!model.containsAttribute("maintenanceRequest")) {
            model.addAttribute("maintenanceRequest", MaintenanceRequest.empty());
        }
        model.addAttribute("showEditModal", false);
        return "appliance-detail";
    }

    @PostMapping("/appliances/{id}/edit")
    public String updateAppliance(
            @PathVariable Long id,
            @Valid @ModelAttribute("applianceRequest") ApplianceRequest applianceRequest,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes,
            Model model
    ) {
        AuthenticatedUser currentUser = currentUserProvider.getCurrentUser();
        Long userId = currentUser.getUserId();

        if (bindingResult.hasErrors()) {
            model.addAttribute("currentUser", currentUser);
            model.addAttribute("unreadAlertCount", alertService.getUnreadAlertCount(userId));
            model.addAttribute("appliance", applianceService.getAppliance(userId, id));
            model.addAttribute("maintenanceHistory", maintenanceService.getMaintenanceHistory(userId, id));
            model.addAttribute("maintenanceRequest", MaintenanceRequest.empty());
            model.addAttribute("activeNav", "dashboard");
            model.addAttribute("showEditModal", true);
            return "appliance-detail";
        }

        applianceService.updateAppliance(userId, id, applianceRequest);
        redirectAttributes.addFlashAttribute("toastMessage", "Appliance details updated.");
        return "redirect:/appliances/" + id;
    }

    @PostMapping("/appliances/{id}/maintenance")
    public String logMaintenance(
            @PathVariable Long id,
            @Valid @ModelAttribute("maintenanceRequest") MaintenanceRequest maintenanceRequest,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes,
            Model model
    ) {
        AuthenticatedUser currentUser = currentUserProvider.getCurrentUser();
        Long userId = currentUser.getUserId();

        if (bindingResult.hasErrors()) {
            model.addAttribute("currentUser", currentUser);
            model.addAttribute("unreadAlertCount", alertService.getUnreadAlertCount(userId));
            model.addAttribute("appliance", applianceService.getAppliance(userId, id));
            model.addAttribute("applianceRequest", applianceService.getApplianceAsRequest(userId, id));
            model.addAttribute("maintenanceHistory", maintenanceService.getMaintenanceHistory(userId, id));
            model.addAttribute("activeNav", "dashboard");
            model.addAttribute("showEditModal", false);
            return "appliance-detail";
        }

        maintenanceService.logMaintenance(userId, id, maintenanceRequest);
        redirectAttributes.addFlashAttribute("toastMessage", "Maintenance logged and next service date recalculated.");
        return "redirect:/appliances/" + id;
    }

    @PostMapping("/appliances/{id}/delete")
    public String deleteAppliance(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Long userId = currentUserProvider.getCurrentUserId();
        applianceService.deleteAppliance(userId, id);
        redirectAttributes.addFlashAttribute("toastMessage", "Appliance removed from your vault.");
        return "redirect:/dashboard";
    }
}
