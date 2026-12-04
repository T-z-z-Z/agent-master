package com.chengming.med.dto.ai;



public record AiCallResult(
        String content,
        boolean degraded,
        String modelName,
        Long callLogId,
        long latencyMs
) {
}
