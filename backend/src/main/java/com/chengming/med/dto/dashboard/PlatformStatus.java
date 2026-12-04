package com.chengming.med.dto.dashboard;



public record PlatformStatus(
        long highRiskPending,
        long overduePending,
        long openBadCases,
        boolean demoMode,
        String aiProvider
) {
}
