package com.chengming.med.dto.knowledge;

import java.time.LocalDateTime;
import java.util.List;


public record KnowledgeDetail(
        long id,
        String title,
        long categoryId,
        String categoryName,
        String summary,
        String content,
        List<String> keywords,
        String source,
        String status,
        String reviewReason,
        Long uploadedBy,
        String uploaderName,
        Long reviewedBy,
        String reviewerName,
        LocalDateTime publishedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
