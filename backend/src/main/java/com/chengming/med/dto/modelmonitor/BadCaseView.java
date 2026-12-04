package com.chengming.med.dto.modelmonitor;

import java.time.LocalDateTime;


public record BadCaseView(
        long id,
        long callLogId,
        String scene,
        String issue,
        String status,
        String createdByName,
        String handledByName,
        LocalDateTime createdAt,
        LocalDateTime handledAt
) {
}
