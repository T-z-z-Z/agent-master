package com.chengming.med.dto.modelmonitor;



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
