package com.chengming.med.dto.healtharchive;

import java.math.BigDecimal;
import java.time.LocalDateTime;


public record CreateHealthRecordRequest(
        String metricType,
        BigDecimal valueNumeric,
        BigDecimal valueSecondary,
        String unit,
        LocalDateTime measuredAt,
        String note
) {
}
