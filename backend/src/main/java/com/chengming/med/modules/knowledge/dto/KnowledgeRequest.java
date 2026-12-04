package com.chengming.med.modules.knowledge.dto;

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
