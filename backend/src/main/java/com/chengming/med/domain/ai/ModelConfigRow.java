package com.chengming.med.domain.ai;

import java.math.BigDecimal;


public record ModelConfigRow(
        long id,
        String provider,
        String modelName,
        int timeoutMs,
        BigDecimal temperature,
        int maxTokens
) {
}
