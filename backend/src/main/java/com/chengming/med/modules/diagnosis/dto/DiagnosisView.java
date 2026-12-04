package com.chengming.med.modules.diagnosis.dto;

import com.chengming.med.modules.knowledge.dto.KnowledgeSummary;

import java.util.List;

public record DiagnosisView(
        long consultationId,
        String aiSuggestion,
        boolean degraded,
        List<SimilarCaseView> similarCases,
        List<KnowledgeSummary> knowledge,
        String disclaimer
) {
}
