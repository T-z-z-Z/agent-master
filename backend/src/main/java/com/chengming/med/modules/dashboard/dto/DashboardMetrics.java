package com.chengming.med.modules.dashboard.dto;

public record DashboardMetrics(
        long todayConsultations,
        long pending,
        long completed,
        double completionRate,
        long aiCallsToday,
        double degradedRate,
        long avgLatencyMs,
        long onlineDoctors,
        long publishedKnowledge,
        long newPatients
) {
}
