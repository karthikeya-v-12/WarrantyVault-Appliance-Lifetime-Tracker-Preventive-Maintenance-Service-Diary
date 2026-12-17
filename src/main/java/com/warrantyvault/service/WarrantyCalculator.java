package com.warrantyvault.service;

import com.warrantyvault.entity.WarrantyStatus;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;

@Service
public class WarrantyCalculator {

    private static final int EXPIRING_SOON_WINDOW_DAYS = 30;

    public LocalDate calculateWarrantyExpiryDate(LocalDate purchaseDate, int warrantyMonths) {
        return purchaseDate.plusMonths(warrantyMonths);
    }

    public WarrantyStatus determineWarrantyStatus(LocalDate warrantyExpiryDate, LocalDate referenceDate) {
        if (warrantyExpiryDate.isBefore(referenceDate)) {
            return WarrantyStatus.EXPIRED;
        }
        LocalDate warningThreshold = referenceDate.plusDays(EXPIRING_SOON_WINDOW_DAYS);
        if (!warrantyExpiryDate.isAfter(warningThreshold)) {
            return WarrantyStatus.EXPIRING_SOON;
        }
        return WarrantyStatus.ACTIVE;
    }

    public LocalDate calculateNextServiceDate(LocalDate anchorDate, int serviceIntervalDays) {
        if (anchorDate == null || serviceIntervalDays <= 0) {
            return null;
        }
        return anchorDate.plusDays(serviceIntervalDays);
    }

    public long calculateDaysRemaining(LocalDate warrantyExpiryDate, LocalDate referenceDate) {
        return ChronoUnit.DAYS.between(referenceDate, warrantyExpiryDate);
    }

    public int calculateWarrantyProgressPercent(LocalDate purchaseDate, LocalDate warrantyExpiryDate, LocalDate referenceDate) {
        long totalDays = ChronoUnit.DAYS.between(purchaseDate, warrantyExpiryDate);
        if (totalDays <= 0) {
            return 100;
        }
        long elapsedDays = ChronoUnit.DAYS.between(purchaseDate, referenceDate);
        if (elapsedDays <= 0) {
            return 0;
        }
        if (elapsedDays >= totalDays) {
            return 100;
        }
        return (int) Math.round((elapsedDays * 100.0) / totalDays);
    }
}
