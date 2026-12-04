package com.chengming.med.dto.healtharchive;

import java.math.BigDecimal;
import java.time.LocalDateTime;


public record TrendPoint(LocalDateTime measuredAt, BigDecimal valueNumeric, BigDecimal valueSecondary, boolean abnormal) {
}
