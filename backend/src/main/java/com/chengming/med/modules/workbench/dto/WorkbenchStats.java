package com.chengming.med.modules.workbench.dto;

public record WorkbenchStats(
        long pending,
        long highRiskPending,
        long processing,
        long todayCompleted,
        long todayAccepted
) {
}
