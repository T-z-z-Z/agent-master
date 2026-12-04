package com.chengming.med.modules.dashboard.dto;

public record PlatformStatus(
        long highRiskPending,
        long overduePending,
        long openBadCases,
        boolean demoMode,
        String aiProvider
) {
}
