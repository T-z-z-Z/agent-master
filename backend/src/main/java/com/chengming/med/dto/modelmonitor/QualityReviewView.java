package com.chengming.med.dto.modelmonitor;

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
