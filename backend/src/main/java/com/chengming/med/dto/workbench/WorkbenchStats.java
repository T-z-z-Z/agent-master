package com.chengming.med.dto.workbench;



public record WorkbenchStats(
        long pending,
        long highRiskPending,
        long processing,
        long todayCompleted,
        long todayAccepted
) {
}
