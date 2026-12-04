package com.chengming.med.modules.auth.dto;

public record RegisterRequest(
        String username,
        String password,
        String displayName,
        String phone,
        String email
) {
}
