package com.chengming.med.domain.diagnosis;

import java.math.BigDecimal;


public record SimilarCaseRow(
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
