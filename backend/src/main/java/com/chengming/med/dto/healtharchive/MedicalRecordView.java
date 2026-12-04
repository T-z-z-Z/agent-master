package com.chengming.med.dto.healtharchive;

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
