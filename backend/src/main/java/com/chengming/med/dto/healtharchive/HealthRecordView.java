package com.chengming.med.dto.healtharchive;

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
