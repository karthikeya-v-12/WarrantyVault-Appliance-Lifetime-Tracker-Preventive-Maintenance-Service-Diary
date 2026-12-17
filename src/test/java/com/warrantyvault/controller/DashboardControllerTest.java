package com.warrantyvault.controller;

import com.warrantyvault.config.SecurityConfig;
import com.warrantyvault.dto.ApplianceResponse;
import com.warrantyvault.dto.DashboardStatsDto;
import com.warrantyvault.dto.ExtractedReceiptDto;
import com.warrantyvault.dto.ReceiptExtractionResponse;
import com.warrantyvault.entity.WarrantyStatus;
import com.warrantyvault.scheduler.WarrantyMaintenanceScheduler;
import com.warrantyvault.security.AuthenticatedUser;
import com.warrantyvault.security.CurrentUserProvider;
import com.warrantyvault.service.AlertService;
import com.warrantyvault.service.ApplianceService;
import com.warrantyvault.service.ReceiptExtractionService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(DashboardController.class)
@Import(SecurityConfig.class)
class DashboardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CurrentUserProvider currentUserProvider;

    @MockitoBean
    private ApplianceService applianceService;

    @MockitoBean
    private AlertService alertService;

    @MockitoBean
    private ReceiptExtractionService receiptExtractionService;

    @MockitoBean
    private WarrantyMaintenanceScheduler scheduler;

    @Test
    void rendersDashboardForAuthenticatedUser() throws Exception {
        AuthenticatedUser principal = new AuthenticatedUser(1L, "Alex", "Morgan", "alex@example.com", "hash");
        when(currentUserProvider.getCurrentUser()).thenReturn(principal);
        when(applianceService.getDashboardStats(1L))
                .thenReturn(new DashboardStatsDto(1, 1, 0, 0, new BigDecimal("1299.00")));
        when(applianceService.searchAppliances(eq(1L), any(), any()))
                .thenReturn(List.of(new ApplianceResponse(
                        10L,
                        "OLED TV",
                        "LG",
                        "Electronics",
                        "SN-100",
                        LocalDate.of(2026, 1, 1),
                        new BigDecimal("1299.00"),
                        24,
                        LocalDate.of(2028, 1, 1),
                        365,
                        LocalDate.of(2027, 1, 1),
                        WarrantyStatus.ACTIVE,
                        null,
                        380,
                        45,
                        Instant.now(),
                        Instant.now()
                )));
        when(alertService.getUnreadAlertCount(1L)).thenReturn(2L);

        mockMvc.perform(get("/dashboard").with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(view().name("dashboard"));
    }

    @Test
    void extractsReceiptIntoFormFragmentViaHtmx() throws Exception {
        AuthenticatedUser principal = new AuthenticatedUser(1L, "Alex", "Morgan", "alex@example.com", "hash");
        when(receiptExtractionService.extractReceipt(any(), any()))
                .thenReturn(new ReceiptExtractionResponse(
                        true,
                        false,
                        "Receipt analyzed by AI.",
                        new ExtractedReceiptDto(
                                "Espresso Machine",
                                "Breville",
                                "Kitchen",
                                LocalDate.of(2026, 5, 10),
                                new BigDecimal("699.95"),
                                24,
                                90
                        )
                ));

        mockMvc.perform(post("/dashboard/extract-receipt")
                        .with(user(principal))
                        .with(csrf())
                        .param("rawInvoiceText", "Breville Espresso Machine $699.95"))
                .andExpect(status().isOk())
                .andExpect(view().name("fragments/appliance-form :: form"))
                .andExpect(model().attribute("extractionSuccess", true));
    }

    @Test
    void rejectsInvalidApplianceFormSubmissionAndRendersDashboardWithErrors() throws Exception {
        AuthenticatedUser principal = new AuthenticatedUser(1L, "Alex", "Morgan", "alex@example.com", "hash");
        when(currentUserProvider.getCurrentUser()).thenReturn(principal);
        when(applianceService.getDashboardStats(1L))
                .thenReturn(new DashboardStatsDto(0, 0, 0, 0, BigDecimal.ZERO));
        when(applianceService.searchAppliances(eq(1L), any(), any())).thenReturn(List.of());
        when(alertService.getUnreadAlertCount(1L)).thenReturn(0L);

        mockMvc.perform(post("/dashboard/appliances")
                        .with(user(principal))
                        .with(csrf())
                        .param("itemName", "")
                        .param("brand", "")
                        .param("category", "Kitchen")
                        .param("purchaseDate", "2026-05-01")
                        .param("purchasePrice", "-10")
                        .param("warrantyMonths", "12")
                        .param("serviceIntervalDays", "180"))
                .andExpect(status().isOk())
                .andExpect(view().name("dashboard"))
                .andExpect(model().attributeHasFieldErrors("applianceRequest", "itemName", "brand", "purchasePrice"));
    }
}
