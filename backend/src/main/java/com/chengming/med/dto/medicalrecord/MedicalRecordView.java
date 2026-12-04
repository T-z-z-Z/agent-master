package com.chengming.med.dto.medicalrecord;

import java.time.LocalDateTime;


public record MedicalRecordView(
        long id,
        long consultationId,
        long patientId,
        long doctorId,
        String doctorName,
        String departmentName,
        String chiefComplaint,
        String presentIllness,
        String diagnosisOpinion,
        String medicalAdvice,
        String status,
        LocalDateTime publishedAt,
        int version,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
