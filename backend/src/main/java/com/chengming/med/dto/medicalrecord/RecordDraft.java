package com.chengming.med.dto.medicalrecord;



public record RecordDraft(
        String chiefComplaint,
        String presentIllness,
        String diagnosisOpinion,
        String medicalAdvice,
        boolean degraded
) {
}
