package com.chengming.med.modules.knowledge.dto;

import java.time.LocalDateTime;

public record KnowledgeSummary(
        long id,
        String title,
        long categoryId,
        String categoryName,
        String summary,
        String status,
        String source,
        LocalDateTime publishedAt,
        LocalDateTime updatedAt,
        double score
) {
}
