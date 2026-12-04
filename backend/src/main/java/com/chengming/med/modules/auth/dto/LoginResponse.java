package com.chengming.med.modules.auth.dto;

import java.time.LocalDateTime;

public record LoginResponse(String token, LocalDateTime expiresAt, UserView user) {
}
