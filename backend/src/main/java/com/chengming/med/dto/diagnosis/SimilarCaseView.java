package com.chengming.med.dto.diagnosis;

import java.math.BigDecimal;


public record SimilarCaseView(
        long id,
        String caseNo,
        int patientAge,
        String patientGender,
        String chiefComplaint,
        String keySymptoms,
        String diagnosis,
        BigDecimal similarityScore,
        int rank
) {
}
