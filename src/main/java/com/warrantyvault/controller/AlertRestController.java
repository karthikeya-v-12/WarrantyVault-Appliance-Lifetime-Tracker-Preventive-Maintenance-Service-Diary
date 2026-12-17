package com.warrantyvault.controller;

import com.warrantyvault.dto.AlertResponse;
import com.warrantyvault.security.CurrentUserProvider;
import com.warrantyvault.service.AlertService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/alerts")
public class AlertRestController {

    private final CurrentUserProvider currentUserProvider;
    private final AlertService alertService;

    public AlertRestController(CurrentUserProvider currentUserProvider, AlertService alertService) {
        this.currentUserProvider = currentUserProvider;
        this.alertService = alertService;
    }

    @GetMapping
    public List<AlertResponse> listAlerts() {
        Long userId = currentUserProvider.getCurrentUserId();
        return alertService.getAlertsForUser(userId);
    }

    @PostMapping("/{id}/acknowledge")
    public ResponseEntity<Void> acknowledge(@PathVariable Long id) {
        Long userId = currentUserProvider.getCurrentUserId();
        alertService.acknowledgeAlert(userId, id);
        return ResponseEntity.noContent().build();
    }
}
