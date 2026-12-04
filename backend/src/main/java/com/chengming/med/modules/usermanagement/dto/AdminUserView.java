package com.chengming.med.modules.usermanagement.dto;

import java.time.LocalDateTime;

public record AdminUserView(
        long id,
        String username,
        String displayName,
        String roleType,
        String status,
        String phone,
        String email,
        Long departmentId,
        String departmentName,
        String title,
        String workStatus,
        LocalDateTime lastLoginAt,
        LocalDateTime createdAt,
        long consultationCount,
        long medicalRecordCount
) {
}
