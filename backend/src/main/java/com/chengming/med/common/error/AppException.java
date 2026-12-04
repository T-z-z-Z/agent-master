package com.chengming.med.common.error;

/**
 * 可预期的业务异常。所有业务模块统一抛出该异常，由全局异常处理器转换为标准响应。
 */
public class AppException extends RuntimeException {

    private final int status;
    private final String code;

    public AppException(int status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public int status() {
        return status;
    }

    public String code() {
        return code;
    }

    public static AppException badRequest(String message) {
        return new AppException(400, "BAD_REQUEST", message);
    }

    public static AppException unauthorized(String message) {
        return new AppException(401, "UNAUTHORIZED", message);
    }

    public static AppException forbidden(String message) {
        return new AppException(403, "FORBIDDEN", message);
    }

    public static AppException notFound(String message) {
        return new AppException(404, "NOT_FOUND", message);
    }

    public static AppException conflict(String message) {
        return new AppException(409, "CONFLICT", message);
    }
}
