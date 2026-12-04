package com.chengming.med.modules.consultation;

import java.time.LocalDateTime;

public record MessageRow(
        long id,
        String senderType,
        Long senderId,
        String messageType,
        String content,
        int sequenceNo,
        LocalDateTime createdAt
) {
}
