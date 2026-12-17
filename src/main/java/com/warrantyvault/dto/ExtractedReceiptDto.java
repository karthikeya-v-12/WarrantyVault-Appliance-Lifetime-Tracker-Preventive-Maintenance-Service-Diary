package com.warrantyvault.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ExtractedReceiptDto(
        String itemName,
        String brand,
        String category,
        LocalDate purchaseDate,
        BigDecimal purchasePrice,
        Integer warrantyMonths,
        Integer serviceIntervalDays
) {
    public static ExtractedReceiptDto empty() {
        return new ExtractedReceiptDto(
                "",
                "",
                "Home Appliance",
                LocalDate.now(),
                BigDecimal.ZERO,
                12,
                180
        );
    }
}
