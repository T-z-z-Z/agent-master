package com.chengming.med.modules.workbench.dto;

import java.time.LocalDateTime;

public record WorkQueueItem(
        long id,
        String consultationNo,
        long patientId,
        String patientName,
        Integer patientAge,
        String patientGender,
        String chiefComplaint,
        String riskLevel,
        String urgency,
        String symptomCategory,
        String status,
        LocalDateTime submittedAt,
        LocalDateTime acceptedAt
) {
}
