package com.chengming.med.common.audit;

import java.time.LocalDateTime;

public record AuditLogView(
        long id,
        Long actorId,
        String actorName,
        String action,
        String targetType,
        Long targetId,
        String beforeSummary,
        String afterSummary,
        String resultStatus,
        String ip,
        LocalDateTime createdAt
) {
}
