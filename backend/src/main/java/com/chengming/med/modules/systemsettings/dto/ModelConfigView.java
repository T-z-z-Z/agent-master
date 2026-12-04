package com.chengming.med.modules.systemsettings.dto;

import java.math.BigDecimal;

public record ModelConfigView(
        long id,
        String provider,
        String modelName,
        boolean defaultModel,
        int timeoutMs,
        BigDecimal temperature,
        int maxTokens,
        BigDecimal failRateThreshold,
        int latencyThresholdMs,
        String status
) {
}
