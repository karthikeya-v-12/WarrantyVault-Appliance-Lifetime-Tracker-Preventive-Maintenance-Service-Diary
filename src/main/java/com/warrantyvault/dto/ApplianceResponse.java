package com.warrantyvault.dto;

import com.warrantyvault.entity.WarrantyStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record ApplianceResponse(
        Long id,
        String itemName,
        String brand,
        String category,
        String serialNumber,
        LocalDate purchaseDate,
        BigDecimal purchasePrice,
        Integer warrantyMonths,
        LocalDate warrantyExpiryDate,
        Integer serviceIntervalDays,
        LocalDate nextServiceDate,
        WarrantyStatus status,
        String notes,
        long daysRemaining,
        int warrantyProgressPercent,
        Instant createdAt,
        Instant updatedAt
) {
}
