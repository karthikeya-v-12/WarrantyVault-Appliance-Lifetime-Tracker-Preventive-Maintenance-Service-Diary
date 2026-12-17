package com.warrantyvault.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record MaintenanceResponse(
        Long id,
        Long applianceId,
        LocalDate serviceDate,
        BigDecimal cost,
        String technician,
        String notes,
        Instant createdAt
) {
}
