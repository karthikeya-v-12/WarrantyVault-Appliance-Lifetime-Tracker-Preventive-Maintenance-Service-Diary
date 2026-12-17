package com.warrantyvault.service;

import com.warrantyvault.dto.ExtractedReceiptDto;
import com.warrantyvault.dto.ReceiptExtractionResponse;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.content.Media;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeType;
import org.springframework.util.MimeTypeUtils;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ReceiptExtractionService {

    private static final Logger log = LoggerFactory.getLogger(ReceiptExtractionService.class);

    private static final Set<String> SUPPORTED_IMAGE_TYPES = Set.of(
            "image/jpeg",
            "image/jpg",
            "image/png"
    );

    private static final String SYSTEM_INSTRUCTIONS = """
            You are an expert receipt and invoice extraction engine for WarrantyVault.
            Extract structured appliance or product purchase details accurately.
            Rules:
            - itemName: concise product or appliance name.
            - brand: manufacturer or brand name.
            - category: one of "Kitchen", "Laundry", "HVAC", "Electronics", "Home Appliance", "Outdoor", or "Other".
            - purchaseDate: ISO-8601 YYYY-MM-DD format. If missing, use today's date.
            - purchasePrice: numeric decimal amount (without currency symbol). If missing, use 0.00.
            - warrantyMonths: integer warranty duration in months (for example, 1 year = 12, 2 years = 24). Default to 12 if unspecified.
            - serviceIntervalDays: recommended preventive maintenance interval in days (for example, 180 for HVAC/refrigerators, 365 for electronics). Default to 180 if unspecified.
            """;

    private final ChatClient chatClient;

    public ReceiptExtractionService(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    public ReceiptExtractionResponse extractReceipt(MultipartFile receiptFile, String rawInvoiceText) {
        boolean hasFile = receiptFile != null && !receiptFile.isEmpty();
        boolean hasText = rawInvoiceText != null && !rawInvoiceText.isBlank();

        if (!hasFile && !hasText) {
            return new ReceiptExtractionResponse(
                    false,
                    true,
                    "Please upload a receipt image (JPG/PNG) or paste invoice text to extract.",
                    ExtractedReceiptDto.empty()
            );
        }

        if (hasFile) {
            return extractFromImage(receiptFile, rawInvoiceText);
        }

        return extractFromText(rawInvoiceText);
    }

    private ReceiptExtractionResponse extractFromImage(MultipartFile receiptFile, String additionalText) {
        String contentType = normalizeContentType(receiptFile.getContentType(), receiptFile.getOriginalFilename());
        if (!SUPPORTED_IMAGE_TYPES.contains(contentType)) {
            return new ReceiptExtractionResponse(
                    false,
                    true,
                    "Unsupported file format. Please upload a JPG or PNG receipt image, or enter details manually.",
                    ExtractedReceiptDto.empty()
            );
        }

        byte[] bytes;
        try {
            bytes = receiptFile.getBytes();
        } catch (IOException ex) {
            log.warn("Failed to read uploaded receipt image bytes", ex);
            return new ReceiptExtractionResponse(
                    false,
                    true,
                    "Could not read the uploaded image. Please enter details manually.",
                    ExtractedReceiptDto.empty()
            );
        }

        MimeType mimeType = resolveMimeType(contentType);
        Media media = new Media(mimeType, new ByteArrayResource(bytes));

        StringBuilder promptBuilder = new StringBuilder("Analyze this receipt image and extract the product, warranty, and service interval fields.");
        if (additionalText != null && !additionalText.isBlank()) {
            promptBuilder.append(" Additional context from user: ").append(additionalText.trim());
        }
        String userPrompt = promptBuilder.toString();

        try {
            ExtractedReceiptDto extracted = chatClient.prompt()
                    .system(SYSTEM_INSTRUCTIONS)
                    .user(userSpec -> userSpec
                            .text(userPrompt)
                            .media(media)
                    )
                    .call()
                    .entity(ExtractedReceiptDto.class);

            return buildSuccessOrFallback(extracted);
        } catch (Exception ex) {
            log.warn("AI receipt image extraction failed, falling back to manual entry: {}", ex.getMessage());
            return buildFallbackResponse();
        }
    }

    private ReceiptExtractionResponse extractFromText(String rawInvoiceText) {
        String trimmedText = rawInvoiceText.trim();
        try {
            ExtractedReceiptDto extracted = chatClient.prompt()
                    .system(SYSTEM_INSTRUCTIONS)
                    .user("Extract product, warranty, and maintenance interval details from this invoice text:\n\n" + trimmedText)
                    .call()
                    .entity(ExtractedReceiptDto.class);

            return buildSuccessOrFallback(extracted);
        } catch (Exception ex) {
            log.warn("AI invoice text extraction failed, falling back to manual entry: {}", ex.getMessage());
            return buildFallbackResponse();
        }
    }

    private ReceiptExtractionResponse buildSuccessOrFallback(ExtractedReceiptDto extracted) {
        if (extracted == null) {
            return buildFallbackResponse();
        }
        ExtractedReceiptDto sanitized = sanitize(extracted);
        return new ReceiptExtractionResponse(
                true,
                false,
                "Receipt analyzed by AI. Please review and verify every field before saving.",
                sanitized
        );
    }

    private ReceiptExtractionResponse buildFallbackResponse() {
        return new ReceiptExtractionResponse(
                false,
                true,
                "AI extraction is currently unavailable or could not parse this receipt. Please fill in the details manually.",
                ExtractedReceiptDto.empty()
        );
    }

    private ExtractedReceiptDto sanitize(ExtractedReceiptDto raw) {
        String itemName = safeText(raw.itemName(), "");
        String brand = safeText(raw.brand(), "");
        String category = safeText(raw.category(), "Home Appliance");

        LocalDate purchaseDate = raw.purchaseDate();
        LocalDate today = LocalDate.now();
        if (purchaseDate == null || purchaseDate.isAfter(today)) {
            purchaseDate = today;
        }

        BigDecimal purchasePrice = raw.purchasePrice();
        if (purchasePrice == null || purchasePrice.compareTo(BigDecimal.ZERO) < 0) {
            purchasePrice = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        } else {
            purchasePrice = purchasePrice.setScale(2, RoundingMode.HALF_UP);
        }

        Integer warrantyMonths = raw.warrantyMonths();
        if (warrantyMonths == null || warrantyMonths < 0 || warrantyMonths > 600) {
            warrantyMonths = 12;
        }

        Integer serviceIntervalDays = raw.serviceIntervalDays();
        if (serviceIntervalDays == null || serviceIntervalDays < 0 || serviceIntervalDays > 3650) {
            serviceIntervalDays = 180;
        }

        return new ExtractedReceiptDto(
                itemName,
                brand,
                category,
                purchaseDate,
                purchasePrice,
                warrantyMonths,
                serviceIntervalDays
        );
    }

    private String safeText(String value, String defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return value.trim();
    }

    private String normalizeContentType(String contentType, String originalFilename) {
        if (contentType != null && !contentType.isBlank()) {
            return contentType.trim().toLowerCase(Locale.ROOT);
        }
        if (originalFilename != null) {
            String lowerName = originalFilename.trim().toLowerCase(Locale.ROOT);
            if (lowerName.endsWith(".png")) {
                return "image/png";
            }
            if (lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg")) {
                return "image/jpeg";
            }
        }
        return "";
    }

    private MimeType resolveMimeType(String contentType) {
        if ("image/png".equals(contentType)) {
            return MimeTypeUtils.IMAGE_PNG;
        }
        return MimeTypeUtils.IMAGE_JPEG;
    }
}
