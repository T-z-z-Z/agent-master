package com.chengming.med.integration.ai;

import com.chengming.med.dto.ai.AiCallRequest;
import com.chengming.med.util.JsonUtil;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import tools.jackson.databind.ObjectMapper;


/**
 * DeepSeek 供应商实现。通过 OpenAI 兼容的 /chat/completions 接口调用，
 * 不依赖第三方 SDK；调用失败统一抛异常，由网关决定降级。
 */
public class DeepSeekAiProvider implements AiProvider {

    private static final Set<String> JSON_TASKS = Set.of("consultation_analysis", "medical_record_draft");
    private static final String REPAIR_INSTRUCTION =
            "上一次输出不是合法 JSON。请只输出 JSON 对象，不要任何解释、不要 Markdown 代码块。";
    private static final ObjectMapper JSON = new ObjectMapper();

    private final String baseUrl;
    private final String apiKey;
    private final String model;
    private final int timeoutMs;
    private final HttpClient httpClient;

    public DeepSeekAiProvider(String baseUrl, String apiKey, String model, int timeoutMs) {
        this.baseUrl = stripTrailingSlash(baseUrl);
        this.apiKey = apiKey;
        this.model = model;
        this.timeoutMs = timeoutMs;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    @Override
    public String generate(AiCallRequest request) throws Exception {
        String taskType = request.taskType() == null ? "" : request.taskType();
        boolean jsonMode = JSON_TASKS.contains(taskType);
        String content = call(request, jsonMode, null);
        if (!jsonMode || isValidJson(content)) {
            return content;
        }
        String repaired = call(request, true, REPAIR_INSTRUCTION);
        if (!isValidJson(repaired)) {
            throw new IllegalStateException("模型未返回合法 JSON");
        }
        return repaired;
    }

    private String call(AiCallRequest request, boolean jsonMode, String extraInstruction) throws Exception {
        String body = buildRequestBody(request, jsonMode, extraInstruction);
        HttpRequest httpRequest = HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions"))
                .timeout(Duration.ofMillis(timeoutMs))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = send(httpRequest);
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("DeepSeek 调用失败：HTTP " + response.statusCode()
                    + " " + truncate(response.body(), 200));
        }
        return extractContent(response.body());
    }

    String buildRequestBody(AiCallRequest request, boolean jsonMode, String extraInstruction) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", model);
        payload.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt(request.taskType())),
                Map.of("role", "user", "content", userContent(request, extraInstruction))));
        payload.put("temperature", 0.4);
        payload.put("max_tokens", 1200);
        payload.put("reasoning_effort", "none");
        if (jsonMode) {
            payload.put("response_format", Map.of("type", "json_object"));
        }
        return JsonUtil.write(payload);
    }

    String systemPrompt(String taskType) {
        return switch (taskType == null ? "" : taskType) {
            case "consultation_chat" -> "你是澄明医疗的智能问诊助手。根据患者主诉和对话历史，用简短、共情的中文继续追问，"
                    + "收集症状持续时间、严重程度、伴随症状、既往史、用药与过敏史。只做信息采集与科普，"
                    + "不给确诊结论，不推荐处方药。";
            case "consultation_analysis" -> "你是临床辅助分析助手。根据问诊信息输出 JSON 对象，字段：summary、analysis、"
                    + "advice、suggestedDepartmentCode、urgency、riskLevel、symptomCategory、careAdvice、visitSignals。"
                    + "suggestedDepartmentCode 只能取 general、respiratory、cardiology、dermatology、pediatrics、ent。"
                    + "riskLevel 只能取 low、medium、high。careAdvice 和 visitSignals 必须是字符串数组。"
                    + "urgency 用中文描述，如「立即就医」「尽快门诊」「2-3 天内门诊」。只输出 JSON，不要解释。";
            case "health_disease" -> "你是健康科普助手。用通俗中文回答疑问，优先依据提供的知识库内容，"
                    + "不提供个体化诊疗与处方。";
            case "health_medication" -> "你是用药科普助手。只提供通用安全原则，不给出个体化剂量与处方，提醒遵医嘱。";
            case "health_report" -> "你是检查报告解读助手。结合报告信息解释常见指标含义，提示复查或就医，不作诊断。";
            case "diagnosis_support" -> "你是医生辅助诊断助手。结合症状、风险等级与相似病例给出鉴别方向和检查建议，"
                    + "仅供医生参考，不替代临床判断。";
            case "medical_record_draft" -> "你是病历书写助手。根据问诊信息输出 JSON 对象，字段：chiefComplaint、"
                    + "presentIllness、diagnosisOpinion、medicalAdvice。只输出 JSON，不要解释。";
            case "knowledge_classify" -> "你是知识库分类助手。根据文档标题与内容，只输出一个分类名称。";
            default -> "你是澄明医疗的 AI 助手。用简短中文回答，内容仅作健康科普，不能替代医生面诊。";
        };
    }

    String userContent(AiCallRequest request) {
        return userContent(request, null);
    }

    private String userContent(AiCallRequest request, String extraInstruction) {
        StringBuilder text = new StringBuilder();
        if (request.userPrompt() != null && !request.userPrompt().isBlank()) {
            text.append(request.userPrompt());
        }
        Map<String, Object> context = new LinkedHashMap<>();
        if (request.context() != null) {
            request.context().forEach((key, value) -> {
                if (!"simulateFailure".equals(key)) {
                    context.put(key, value);
                }
            });
        }
        if (!context.isEmpty()) {
            text.append("\n\n上下文（JSON）：\n").append(JsonUtil.write(context));
        }
        if (extraInstruction != null && !extraInstruction.isBlank()) {
            text.append("\n\n").append(extraInstruction);
        }
        return text.toString();
    }

    String extractContent(String responseBody) {
        Map<String, Object> body = JsonUtil.readObject(responseBody);
        Object choices = body.get("choices");
        if (choices instanceof List<?> list && !list.isEmpty() && list.get(0) instanceof Map<?, ?> choice) {
            Object message = choice.get("message");
            if (message instanceof Map<?, ?> msg) {
                Object content = msg.get("content");
                if (content != null && !String.valueOf(content).isBlank()) {
                    return String.valueOf(content);
                }
            }
        }
        throw new IllegalStateException("DeepSeek 返回内容为空");
    }

    protected HttpResponse<String> send(HttpRequest request) throws IOException, InterruptedException {
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private boolean isValidJson(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        try {
            return JSON.readValue(text, Map.class) != null;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private static String stripTrailingSlash(String value) {
        if (value == null || value.isBlank()) {
            return "https://api.deepseek.com";
        }
        String trimmed = value.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
