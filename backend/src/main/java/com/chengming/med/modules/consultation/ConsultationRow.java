package com.chengming.med.modules.consultation;

import java.time.LocalDateTime;

public record ConsultationRow(
        long id,
        String consultationNo,
        long patientId,
        Long departmentId,
        Long suggestedDepartmentId,
        Long doctorId,
        String status,
        String riskLevel,
        String chiefComplaint,
        String symptomSummary,
        String aiAnalysis,
        String aiAdvice,
        String urgency,
        String symptomCategory,
        String closeReason,
        LocalDateTime submittedAt,
        LocalDateTime acceptedAt,
        LocalDateTime completedAt,
        LocalDateTime closedAt,
        int version,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        String departmentName,
        String suggestedDepartmentName,
        String doctorName,
        String patientName
) {
}
