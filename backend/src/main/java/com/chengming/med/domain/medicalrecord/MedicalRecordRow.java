package com.chengming.med.domain.medicalrecord;

import java.time.LocalDateTime;


public record MedicalRecordRow(
        long id,
        long consultationId,
        long patientId,
        long doctorId,
        String chiefComplaint,
        String presentIllness,
        String diagnosisOpinion,
        String medicalAdvice,
        String status,
        LocalDateTime publishedAt,
        int version,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        String doctorName,
        String departmentName
) {
}
