package com.chengming.med.dto.config;

import java.time.LocalDateTime;


public record ConfigItem(
        long id,
        String group,
        String key,
        String value,
        String valueType,
        String description,
        Long updatedBy,
        LocalDateTime updatedAt
) {
}
