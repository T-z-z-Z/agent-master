package com.chengming.med.domain.auth;

import java.time.LocalDateTime;


public record SessionRow(
        String sessionId,
        long userId,
        LocalDateTime expiresAt,
        LocalDateTime revokedAt,
        AccountRow account
) {
}
