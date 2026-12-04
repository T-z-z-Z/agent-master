package com.chengming.med.domain.consultation;

import java.math.BigDecimal;


public record SymptomRow(
        long consultationId,
        String chiefComplaint,
        String durationText,
        String severity,
        BigDecimal temperatureC,
        String accompanyingSymptoms,
        String pastHistory,
        String allergyHistory,
        String medicationHistory,
        String symptomCategory,
        boolean durationFilled,
        boolean accompanyingFilled,
        boolean pastHistoryFilled
) {
}
