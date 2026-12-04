package com.chengming.med.modules.consultation.dto;

import java.time.LocalDateTime;

public record MessageView(
        long id,
        String senderType,
        String messageType,
        String content,
        int sequenceNo,
        LocalDateTime createdAt
) {
}
