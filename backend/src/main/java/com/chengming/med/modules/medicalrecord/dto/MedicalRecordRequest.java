package com.chengming.med.modules.medicalrecord.dto;

public record MedicalRecordRequest(
        String chiefComplaint,
        String presentIllness,
        String diagnosisOpinion,
        String medicalAdvice,
        String action,
        Integer version
) {
}
