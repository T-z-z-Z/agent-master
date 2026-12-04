package com.chengming.med.modules.usermanagement.dto;

public record CreateStaffRequest(
        String role,
        String username,
        String password,
        String realName,
        Long departmentId,
        String title,
        String introduction,
        String phone,
        String email
) {
}
