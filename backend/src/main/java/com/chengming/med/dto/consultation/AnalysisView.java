package com.chengming.med.dto.consultation;

import java.util.List;


public record AnalysisView(
        String summary,
        String analysis,
        String advice,
        Long suggestedDepartmentId,
        String suggestedDepartmentName,
        String urgency,
        String riskLevel,
        String symptomCategory,
        List<String> careAdvice,
        List<String> visitSignals,
        boolean degraded,
        String disclaimer
) {
}
