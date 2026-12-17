package com.warrantyvault.controller;

import com.warrantyvault.dto.AlertResponse;
import com.warrantyvault.security.AuthenticatedUser;
import com.warrantyvault.security.CurrentUserProvider;
import com.warrantyvault.service.AlertService;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AlertWebController {

    private final CurrentUserProvider currentUserProvider;
    private final AlertService alertService;

    public AlertWebController(CurrentUserProvider currentUserProvider, AlertService alertService) {
        this.currentUserProvider = currentUserProvider;
        this.alertService = alertService;
    }

    @GetMapping("/alerts")
    public String alertsPage(Model model) {
        AuthenticatedUser currentUser = currentUserProvider.getCurrentUser();
        Long userId = currentUser.getUserId();
        List<AlertResponse> alerts = alertService.getAlertsForUser(userId);
        long unreadCount = alertService.getUnreadAlertCount(userId);

        model.addAttribute("currentUser", currentUser);
        model.addAttribute("alerts", alerts);
        model.addAttribute("unreadAlertCount", unreadCount);
        model.addAttribute("activeNav", "alerts");
        return "alerts";
    }

    @PostMapping("/alerts/{id}/acknowledge")
    public String acknowledgeAlert(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Long userId = currentUserProvider.getCurrentUserId();
        alertService.acknowledgeAlert(userId, id);
        redirectAttributes.addFlashAttribute("toastMessage", "Alert marked as read.");
        return "redirect:/alerts";
    }

    @PostMapping("/alerts/acknowledge-all")
    public String acknowledgeAllAlerts(RedirectAttributes redirectAttributes) {
        Long userId = currentUserProvider.getCurrentUserId();
        alertService.acknowledgeAllAlerts(userId);
        redirectAttributes.addFlashAttribute("toastMessage", "All alerts marked as read.");
        return "redirect:/alerts";
    }
}
