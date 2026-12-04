package com.chengming.med.common.auth;

import java.util.Set;

/**
 * 当前登录用户快照，由认证拦截器写入请求上下文。
 */
public record CurrentUser(
        long id,
        String username,
        String roleType,
        String displayName,
        Long departmentId,
        String departmentName,
        Set<String> permissions,
        String ip,
        String userAgent
) {

    public boolean hasPermission(String permission) {
        return permissions != null && permissions.contains(permission);
    }

    public boolean isPatient() {
        return "patient".equals(roleType);
    }

    public boolean isDoctor() {
        return "doctor".equals(roleType);
    }

    public boolean isAdmin() {
        return "admin".equals(roleType);
    }
}
