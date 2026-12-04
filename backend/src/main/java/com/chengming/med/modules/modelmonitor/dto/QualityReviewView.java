package com.chengming.med.modules.modelmonitor.dto;

import java.time.LocalDateTime;

public record QualityReviewView(
        long id,
        long callLogId,
        String scene,
        String taskType,
        int score,
        String comment,
        String reviewerName,
        LocalDateTime reviewedAt
) {
}
