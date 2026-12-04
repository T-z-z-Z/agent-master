package com.chengming.med.dto.diagnosis;

import com.chengming.med.dto.knowledge.KnowledgeSummary;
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
