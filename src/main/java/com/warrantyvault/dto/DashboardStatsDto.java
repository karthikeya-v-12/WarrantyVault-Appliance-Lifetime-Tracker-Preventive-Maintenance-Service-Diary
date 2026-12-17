package com.warrantyvault.dto;

import java.math.BigDecimal;

public record DashboardStatsDto(
        long totalAssets,
        long activeWarranties,
        long expiringSoon,
        long expired,
        BigDecimal totalAssetValue
) {
}
