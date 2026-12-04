package com.chengming.med.dto.medicalrecord;



public record MedicalRecordRequest(
        String chiefComplaint,
        String presentIllness,
        String diagnosisOpinion,
        String medicalAdvice,
        String action,
        Integer version
) {
}
