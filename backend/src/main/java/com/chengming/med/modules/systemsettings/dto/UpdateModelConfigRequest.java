package com.chengming.med.modules.systemsettings.dto;

import java.math.BigDecimal;

public record UpdateModelConfigRequest(
        Integer timeoutMs,
        BigDecimal temperature,
        Integer maxTokens,
        BigDecimal failRateThreshold,
        Integer latencyThresholdMs
) {
}
