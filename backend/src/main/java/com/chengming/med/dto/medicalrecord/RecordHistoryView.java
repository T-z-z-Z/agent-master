package com.chengming.med.dto.medicalrecord;

import java.time.LocalDateTime;


public record RecordHistoryView(
        long id,
        Long changedBy,
        String changedByName,
        String changeSummary,
        LocalDateTime createdAt
) {
}
