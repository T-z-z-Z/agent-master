package com.chengming.med.modules.medicalrecord.dto;

import java.time.LocalDateTime;

public record RecordHistoryView(
        long id,
        Long changedBy,
        String changedByName,
        String changeSummary,
        LocalDateTime createdAt
) {
}
