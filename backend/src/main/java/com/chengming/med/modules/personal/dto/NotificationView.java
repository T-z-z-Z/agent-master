package com.chengming.med.modules.personal.dto;

import java.time.LocalDateTime;

public record NotificationView(
        long id,
        String type,
        String title,
        String content,
        String relatedType,
        Long relatedId,
        boolean read,
        LocalDateTime createdAt
) {
}
