package com.chengming.med.dto.knowledge;

import java.util.List;


public record KnowledgeRequest(
        String title,
        Long categoryId,
        String summary,
        String content,
        List<String> keywords,
        String source
) {
}
