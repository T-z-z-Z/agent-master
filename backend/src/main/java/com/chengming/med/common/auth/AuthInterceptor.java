package com.chengming.med.common.auth;

import com.chengming.med.common.error.AppException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;

/**
 * 统一认证与接口级权限守卫。
 * <p>认证失败返回 401，权限不足返回 403；错误响应不暴露受保护数据是否存在。</p>
 */
public class AuthInterceptor implements HandlerInterceptor {

    private final TokenAuthenticator tokenAuthenticator;

    public AuthInterceptor(TokenAuthenticator tokenAuthenticator) {
        this.tokenAuthenticator = tokenAuthenticator;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        String token = extractToken(request);
        if (token == null || token.isBlank()) {
            writeError(response, 401, "UNAUTHORIZED", "请先登录");
            return false;
        }

        CurrentUser user;
        try {
            user = tokenAuthenticator.authenticate(token);
        } catch (AppException ex) {
            writeError(response, ex.status(), ex.code(), ex.getMessage());
            return false;
        }
        UserContext.set(user);

        RequirePermission required = handlerMethod.getMethodAnnotation(RequirePermission.class);
        if (required == null) {
            required = handlerMethod.getBeanType().getAnnotation(RequirePermission.class);
        }
        if (required != null && !user.hasPermission(required.value())) {
            writeError(response, 403, "FORBIDDEN", "没有执行该操作的权限");
            return false;
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.clear();
    }

    static String extractToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header == null) {
            return null;
        }
        if (header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return header.substring(7).trim();
        }
        return header.trim();
    }

    private void writeError(HttpServletResponse response, int status, String code, String message) throws Exception {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/json;charset=UTF-8");
        String body = "{\"code\":" + status + ",\"message\":\"" + escape(message) + "\",\"data\":null}";
        response.getWriter().write(body);
    }

    private String escape(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
