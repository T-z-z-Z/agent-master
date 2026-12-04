package com.chengming.med.modules.healtharchive.dto;

import java.time.LocalDateTime;

public record MedicalRecordView(
        long id,
        long consultationId,
        String doctorName,
        String departmentName,
        String chiefComplaint,
        String presentIllness,
        String diagnosisOpinion,
        String medicalAdvice,
        LocalDateTime publishedAt
) {
}
