package com.chengming.med.modules.consultation.dto;

import java.util.List;

public record ConsultationDetail(
        ConsultationView consultation,
        List<MessageView> messages,
        SymptomView symptom,
        int patientMessageCount,
        int maxRounds,
        boolean canAnalyze,
        boolean canSubmit,
        List<String> missingForSubmit
) {
}
