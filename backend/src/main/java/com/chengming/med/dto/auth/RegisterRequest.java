package com.chengming.med.dto.auth;



public record RegisterRequest(
        String username,
        String password,
        String displayName,
        String phone,
        String email
) {
}
