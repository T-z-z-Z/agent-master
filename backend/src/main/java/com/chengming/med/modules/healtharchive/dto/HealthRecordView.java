package com.chengming.med.modules.healtharchive.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record HealthRecordView(
        long id,
        String metricType,
        BigDecimal valueNumeric,
        BigDecimal valueSecondary,
        String unit,
        LocalDateTime measuredAt,
        boolean abnormal,
        String note
) {
}
