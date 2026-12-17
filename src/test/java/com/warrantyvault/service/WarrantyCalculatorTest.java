package com.warrantyvault.service;

import com.warrantyvault.entity.WarrantyStatus;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WarrantyCalculatorTest {

    private final WarrantyCalculator calculator = new WarrantyCalculator();

    @Test
    void calculatesExpiryAndStatusesDeterministically() {
        LocalDate purchaseDate = LocalDate.of(2025, 1, 15);
        LocalDate expiryDate = calculator.calculateWarrantyExpiryDate(purchaseDate, 24);
        assertThat(expiryDate).isEqualTo(LocalDate.of(2027, 1, 15));

        assertThat(calculator.determineWarrantyStatus(expiryDate, LocalDate.of(2026, 12, 1))).isEqualTo(WarrantyStatus.ACTIVE);
        assertThat(calculator.determineWarrantyStatus(expiryDate, LocalDate.of(2026, 12, 16))).isEqualTo(WarrantyStatus.EXPIRING_SOON);
        assertThat(calculator.determineWarrantyStatus(expiryDate, LocalDate.of(2027, 1, 15))).isEqualTo(WarrantyStatus.EXPIRING_SOON);
        assertThat(calculator.determineWarrantyStatus(expiryDate, LocalDate.of(2027, 1, 16))).isEqualTo(WarrantyStatus.EXPIRED);
    }

    @Test
    void calculatesNextServiceAndProgress() {
        LocalDate serviceDate = LocalDate.of(2026, 6, 1);
        assertThat(calculator.calculateNextServiceDate(serviceDate, 180)).isEqualTo(LocalDate.of(2026, 11, 28));
        assertThat(calculator.calculateNextServiceDate(serviceDate, 0)).isNull();

        LocalDate purchase = LocalDate.of(2026, 1, 1);
        LocalDate expiry = LocalDate.of(2026, 1, 11);
        assertThat(calculator.calculateWarrantyProgressPercent(purchase, expiry, LocalDate.of(2026, 1, 6))).isEqualTo(50);
    }
}
