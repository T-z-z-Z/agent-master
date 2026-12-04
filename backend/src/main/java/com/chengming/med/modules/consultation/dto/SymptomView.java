package com.chengming.med.modules.consultation.dto;

import java.math.BigDecimal;

public record SymptomView(
        String chiefComplaint,
        String durationText,
        String severity,
        BigDecimal temperatureC,
        String accompanyingSymptoms,
        String pastHistory,
        String allergyHistory,
        String medicationHistory,
        String symptomCategory,
        int completion
) {
}
