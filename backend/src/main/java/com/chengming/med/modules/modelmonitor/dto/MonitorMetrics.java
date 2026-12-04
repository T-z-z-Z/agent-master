package com.chengming.med.modules.modelmonitor.dto;

public record MonitorMetrics(
        long totalCalls,
        long successCalls,
        long failedCalls,
        long degradedCalls,
        double successRate,
        double failureRate,
        double degradedRate,
        long avgLatencyMs,
        long todayCalls,
        String alertMessage
) {
}
