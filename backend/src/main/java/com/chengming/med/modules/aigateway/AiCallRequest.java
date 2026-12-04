package com.chengming.med.modules.aigateway;

import java.util.Map;

/**
 * 统一模型调用请求。业务模块只描述任务与上下文，不直接接触供应商 SDK。
 */
public record AiCallRequest(
        String scene,
        String taskType,
        String bizType,
        Long bizId,
        String userPrompt,
        String fallbackContent,
        Map<String, Object> context
) {

    public Object contextValue(String key) {
        return context == null ? null : context.get(key);
    }

    public String contextString(String key, String defaultValue) {
        Object value = contextValue(key);
        return value == null ? defaultValue : String.valueOf(value);
    }

    public boolean contextBoolean(String key) {
        Object value = contextValue(key);
        return value instanceof Boolean b ? b : Boolean.parseBoolean(String.valueOf(value));
    }
}
