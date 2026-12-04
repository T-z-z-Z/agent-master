package com.chengming.med.dto.consultation;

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
