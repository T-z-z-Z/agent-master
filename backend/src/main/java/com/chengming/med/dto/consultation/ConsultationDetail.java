package com.chengming.med.dto.consultation;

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
