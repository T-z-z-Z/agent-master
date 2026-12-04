package com.chengming.med.dto.auth;

import java.time.LocalDateTime;


public record LoginResponse(String token, LocalDateTime expiresAt, UserView user) {
}
