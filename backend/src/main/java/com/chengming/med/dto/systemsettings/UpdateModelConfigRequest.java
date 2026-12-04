package com.chengming.med.dto.systemsettings;

import java.math.BigDecimal;


public record UpdateModelConfigRequest(
        Integer timeoutMs,
        BigDecimal temperature,
        Integer maxTokens,
        BigDecimal failRateThreshold,
        Integer latencyThresholdMs
) {
}
