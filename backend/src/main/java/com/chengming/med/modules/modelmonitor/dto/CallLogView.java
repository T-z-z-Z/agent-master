package com.chengming.med.modules.modelmonitor.dto;

import java.time.LocalDateTime;

public record CallLogView(
        long id,
        String scene,
        String taskType,
        String modelName,
        LocalDateTime startedAt,
        long latencyMs,
        String status,
        boolean degraded,
        long totalTokens,
        String bizType,
        Long bizId,
        String errorMessage
) {
}
