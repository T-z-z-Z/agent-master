package com.chengming.med.dto.modelmonitor;

import java.time.LocalDateTime;


public record CallLogDetail(
        long id,
        String scene,
        String taskType,
        String modelName,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        long latencyMs,
        String status,
        boolean degraded,
        long promptTokens,
        long completionTokens,
        long totalTokens,
        String bizType,
        Long bizId,
        String inputDigest,
        String outputDigest,
        String errorMessage
) {
}
