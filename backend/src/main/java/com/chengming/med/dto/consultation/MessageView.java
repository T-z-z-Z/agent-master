package com.chengming.med.dto.consultation;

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
