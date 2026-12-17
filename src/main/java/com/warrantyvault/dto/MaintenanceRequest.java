package com.warrantyvault.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

public record MaintenanceRequest(
        @NotNull(message = "Service date is required")
        @PastOrPresent(message = "Service date cannot be in the future")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate serviceDate,

        @NotNull(message = "Service cost is required")
        @DecimalMin(value = "0.00", message = "Cost cannot be negative")
        @Digits(integer = 10, fraction = 2, message = "Cost must have at most 2 decimal places")
        BigDecimal cost,

        @NotBlank(message = "Technician or service provider is required")
        @Size(max = 150, message = "Technician name must be at most 150 characters")
        String technician,

        @Size(max = 4000, message = "Notes must be at most 4000 characters")
        String notes
) {
    public static MaintenanceRequest empty() {
        return new MaintenanceRequest(LocalDate.now(), BigDecimal.ZERO, "", "");
    }
}
