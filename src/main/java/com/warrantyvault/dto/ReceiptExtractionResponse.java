package com.warrantyvault.dto;

public record ReceiptExtractionResponse(
        boolean success,
        boolean fallbackUsed,
        String message,
        ExtractedReceiptDto data
) {
}
