package com.chengming.med.common.util;

import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

/**
 * 轻量 JSON 工具。用于 JSON 列与 AI 结构化输出的解析，解析失败一律返回空结构，由业务层降级。
 */
public final class JsonUtil {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private JsonUtil() {
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> readObject(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return MAPPER.readValue(json, Map.class);
        } catch (RuntimeException ex) {
            return Map.of();
        }
    }

    public static List<String> readStringList(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return MAPPER.readValue(json, new tools.jackson.core.type.TypeReference<List<String>>() {
            });
        } catch (RuntimeException ex) {
            return List.of();
        }
    }

    public static String write(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (RuntimeException ex) {
            return "[]";
        }
    }

    public static String string(Map<String, Object> map, String key, String defaultValue) {
        Object value = map.get(key);
        return value == null ? defaultValue : String.valueOf(value);
    }

    public static List<String> stringList(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return List.of();
    }
}
