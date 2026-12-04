package com.chengming.med.modules.healthconsult.dto;

import java.time.LocalDateTime;

public record HealthConsultView(
        long id,
        String type,
        String question,
        String answer,
        String sourceType,
        Long knowledgeId,
        Long reportId,
        LocalDateTime createdAt,
        boolean degraded,
        String disclaimer
) {
}
