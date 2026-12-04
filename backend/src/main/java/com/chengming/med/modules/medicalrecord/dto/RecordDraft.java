package com.chengming.med.modules.medicalrecord.dto;

public record RecordDraft(
        String chiefComplaint,
        String presentIllness,
        String diagnosisOpinion,
        String medicalAdvice,
        boolean degraded
) {
}
