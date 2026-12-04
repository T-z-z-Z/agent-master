package com.chengming.med.modules.auth;

public record AccountRow(
        long id,
        String username,
        String passwordHash,
        String roleType,
        String displayName,
        String phone,
        String email,
        String status,
        Long departmentId,
        String departmentName
) {
}
