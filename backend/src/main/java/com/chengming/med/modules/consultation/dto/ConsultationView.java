package com.chengming.med.modules.consultation.dto;

import java.time.LocalDateTime;

public record ConsultationView(
        long id,
        String consultationNo,
        String status,
        String riskLevel,
        String chiefComplaint,
        String symptomSummary,
        String aiAnalysis,
        String aiAdvice,
        String urgency,
        String symptomCategory,
        Long suggestedDepartmentId,
        String suggestedDepartmentName,
        Long departmentId,
        String departmentName,
        Long doctorId,
        String doctorName,
        boolean redFlag,
        String closeReason,
        LocalDateTime createdAt,
        LocalDateTime submittedAt,
        LocalDateTime acceptedAt,
        LocalDateTime completedAt,
        String disclaimer
) {
}
