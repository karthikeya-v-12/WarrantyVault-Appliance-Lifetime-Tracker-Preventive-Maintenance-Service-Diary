package com.warrantyvault.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

public record ApplianceRequest(
        @NotBlank(message = "Item name is required")
        @Size(max = 160, message = "Item name must be at most 160 characters")
        String itemName,

        @NotBlank(message = "Brand is required")
        @Size(max = 120, message = "Brand must be at most 120 characters")
        String brand,

        @NotBlank(message = "Category is required")
        @Size(max = 80, message = "Category must be at most 80 characters")
        String category,

        @Size(max = 120, message = "Serial number must be at most 120 characters")
        String serialNumber,

        @NotNull(message = "Purchase date is required")
        @PastOrPresent(message = "Purchase date cannot be in the future")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate purchaseDate,

        @NotNull(message = "Purchase price is required")
        @DecimalMin(value = "0.00", message = "Purchase price cannot be negative")
        @Digits(integer = 10, fraction = 2, message = "Purchase price must have at most 2 decimal places")
        BigDecimal purchasePrice,

        @NotNull(message = "Warranty months is required")
        @Min(value = 0, message = "Warranty months cannot be negative")
        @Max(value = 600, message = "Warranty months cannot exceed 600")
        Integer warrantyMonths,

        @NotNull(message = "Service interval is required")
        @Min(value = 0, message = "Service interval cannot be negative")
        @Max(value = 3650, message = "Service interval cannot exceed 3650 days")
        Integer serviceIntervalDays,

        @Size(max = 4000, message = "Notes must be at most 4000 characters")
        String notes
) {
    public static ApplianceRequest empty() {
        return new ApplianceRequest(
                "",
                "",
                "Home Appliance",
                "",
                LocalDate.now(),
                BigDecimal.ZERO,
                12,
                180,
                ""
        );
    }

    public static ApplianceRequest fromExtracted(ExtractedReceiptDto extracted) {
        if (extracted == null) {
            return empty();
        }
        String itemName = extracted.itemName();
        if (itemName == null) {
            itemName = "";
        }
        String brand = extracted.brand();
        if (brand == null) {
            brand = "";
        }
        String category = extracted.category();
        if (category == null || category.isBlank()) {
            category = "Home Appliance";
        }
        LocalDate purchaseDate = extracted.purchaseDate();
        if (purchaseDate == null || purchaseDate.isAfter(LocalDate.now())) {
            purchaseDate = LocalDate.now();
        }
        BigDecimal purchasePrice = extracted.purchasePrice();
        if (purchasePrice == null || purchasePrice.compareTo(BigDecimal.ZERO) < 0) {
            purchasePrice = BigDecimal.ZERO;
        }
        Integer warrantyMonths = extracted.warrantyMonths();
        if (warrantyMonths == null || warrantyMonths < 0) {
            warrantyMonths = 12;
        }
        Integer serviceIntervalDays = extracted.serviceIntervalDays();
        if (serviceIntervalDays == null || serviceIntervalDays < 0) {
            serviceIntervalDays = 180;
        }
        return new ApplianceRequest(
                itemName,
                brand,
                category,
                "",
                purchaseDate,
                purchasePrice,
                warrantyMonths,
                serviceIntervalDays,
                ""
        );
    }
}
