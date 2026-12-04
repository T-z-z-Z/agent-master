package com.chengming.med.modules.healtharchive.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TrendPoint(LocalDateTime measuredAt, BigDecimal valueNumeric, BigDecimal valueSecondary, boolean abnormal) {
}
