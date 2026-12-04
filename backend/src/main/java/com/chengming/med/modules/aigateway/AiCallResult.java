package com.chengming.med.modules.aigateway;

public record AiCallResult(
        String content,
        boolean degraded,
        String modelName,
        Long callLogId,
        long latencyMs
) {
}
