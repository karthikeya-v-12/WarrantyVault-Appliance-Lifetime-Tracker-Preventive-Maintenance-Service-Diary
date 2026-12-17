package com.warrantyvault.dto;

public record SchedulerRunResult(
        int appliancesChecked,
        int statusesUpdated,
        int alertsCreated
) {
}
