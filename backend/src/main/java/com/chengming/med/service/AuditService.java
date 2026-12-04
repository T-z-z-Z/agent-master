package com.chengming.med.service;

import com.chengming.med.repository.AuditRepository;
import com.chengming.med.security.CurrentUser;
import com.chengming.med.security.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;


/**
 * 全平台唯一审计入口。关键操作必须在此留痕，且不得写入密码、完整对话等敏感内容。
 */
@Service
public class AuditService {

    private final AuditRepository auditRepository;

    public AuditService(AuditRepository auditRepository) {
        this.auditRepository = auditRepository;
    }

    public void record(String action, String targetType, Long targetId, String beforeSummary, String afterSummary) {
        CurrentUser user = UserContext.get();
        HttpServletRequest request = currentRequest();
        auditRepository.insert(
                user == null ? null : user.id(),
                user == null ? "系统" : user.displayName(),
                action, targetType, targetId, beforeSummary, afterSummary,
                "success",
                request == null ? null : request.getRemoteAddr(),
                request == null ? null : truncate(request.getHeader("User-Agent"), 255)
        );
    }

    public void recordFailure(String action, String targetType, Long targetId, String reason) {
        CurrentUser user = UserContext.get();
        HttpServletRequest request = currentRequest();
        auditRepository.insert(
                user == null ? null : user.id(),
                user == null ? "系统" : user.displayName(),
                action, targetType, targetId, null,
                "{\"reason\":\"" + escape(reason) + "\"}",
                "failure",
                request == null ? null : request.getRemoteAddr(),
                request == null ? null : truncate(request.getHeader("User-Agent"), 255)
        );
    }

    private HttpServletRequest currentRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return attributes.getRequest();
        }
        return null;
    }

    private String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }

    private String escape(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
