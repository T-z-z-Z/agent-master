package com.chengming.med.modules.auth.dto;

import java.util.Set;

public record UserView(
        long id,
        String username,
        String displayName,
        String roleType,
        String phone,
        String email,
        String status,
        Long departmentId,
        String departmentName,
        Set<String> permissions
) {
}
