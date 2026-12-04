package com.chengming.med.modules.personal.dto;

import java.time.LocalDateTime;

public record FavoriteView(
        long id,
        String targetType,
        long targetId,
        String title,
        String subtitle,
        String status,
        boolean available,
        LocalDateTime createdAt
) {
}
