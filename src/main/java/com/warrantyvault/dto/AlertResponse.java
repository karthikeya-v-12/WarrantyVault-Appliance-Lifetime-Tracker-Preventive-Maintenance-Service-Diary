package com.warrantyvault.dto;

import com.warrantyvault.entity.AlertType;
import java.time.Instant;
import java.time.LocalDate;

public record AlertResponse(
        Long id,
        Long applianceId,
        String applianceName,
        AlertType alertType,
        String title,
        String message,
        LocalDate dueDate,
        boolean acknowledged,
        Instant createdAt
) {
}
