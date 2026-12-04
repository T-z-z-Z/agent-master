package com.chengming.med.dto.dashboard;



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
