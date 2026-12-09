package com.chengming.med.integration.ai;

import com.chengming.med.dto.ai.AiCallRequest;
import com.chengming.med.util.JsonUtil;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DeepSeekAiProviderTest {

    private static final AiCallRequest CHAT = new AiCallRequest(
            "consultation", "consultation_chat", "consultation", 1L,
            "我咳嗽三天了", "兜底", Map.of("round", 1, "severity", "moderate"));

    private static final AiCallRequest ANALYSIS = new AiCallRequest(
            "consultation", "consultation_analysis", "consultation", 1L,
            "请生成结构化症状分析。", "兜底", Map.of("chiefComplaint", "咳嗽三天"));

    private static HttpResponse<String> response(int status, String body) {
        @SuppressWarnings("unchecked")
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(status);
        when(response.body()).thenReturn(body);
        return response;
    }

    private static String completion(String content) {
        String escaped = content.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
        return "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"" + escaped + "\"}}]}";
    }

    private static class StubProvider extends DeepSeekAiProvider {
        final Deque<HttpResponse<String>> responses = new ArrayDeque<>();
        final List<HttpRequest> requests = new ArrayList<>();

        StubProvider() {
            super("https://api.deepseek.com", "sk-test", "deepseek-flash", 25000);
        }

        @Override
        protected HttpResponse<String> send(HttpRequest request) {
            requests.add(request);
            return responses.removeFirst();
        }
    }

    @Test
    void buildsOpenAiCompatibleRequestAndReturnsContent() throws Exception {
        StubProvider provider = new StubProvider();
        provider.responses.add(response(200, completion("请问症状持续多久了？")));

        String content = provider.generate(CHAT);

        assertThat(content).isEqualTo("请问症状持续多久了？");
        HttpRequest sent = provider.requests.getFirst();
        assertThat(sent.uri().toString()).isEqualTo("https://api.deepseek.com/chat/completions");
        assertThat(sent.headers().firstValue("Authorization")).contains("Bearer sk-test");
        Map<String, Object> body = JsonUtil.readObject(
                provider.buildRequestBody(CHAT, false, null));
        assertThat(body.get("model")).isEqualTo("deepseek-flash");
        assertThat(body.get("reasoning_effort")).isEqualTo("none");
        assertThat(body.get("temperature")).isEqualTo(0.4);
        assertThat(String.valueOf(body.get("messages")))
                .contains("我咳嗽三天了").contains("round").contains("智能问诊助手");
    }

    @Test
    void jsonTasksRequestJsonModeAndOtherTasksDoNot() {
        StubProvider provider = new StubProvider();

        assertThat(provider.buildRequestBody(ANALYSIS, true, null))
                .contains("response_format").contains("json_object");
        assertThat(provider.buildRequestBody(CHAT, false, null))
                .doesNotContain("response_format");
        assertThat(provider.systemPrompt("consultation_analysis")).contains("JSON");
        assertThat(provider.systemPrompt("medical_record_draft")).contains("JSON");
    }

    @Test
    void repairsInvalidJsonOnce() throws Exception {
        StubProvider provider = new StubProvider();
        provider.responses.add(response(200, completion("我先解释一下，这不是 JSON")));
        provider.responses.add(response(200, completion("{\"summary\":\"咳嗽三天\"}")));

        String content = provider.generate(ANALYSIS);

        assertThat(content).isEqualTo("{\"summary\":\"咳嗽三天\"}");
        assertThat(provider.requests).hasSize(2);
    }

    @Test
    void invalidJsonAfterRepairThrows() {
        StubProvider provider = new StubProvider();
        provider.responses.add(response(200, completion("不是 JSON")));
        provider.responses.add(response(200, completion("仍然不是 JSON")));

        assertThatThrownBy(() -> provider.generate(ANALYSIS))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JSON");
    }

    @Test
    void nonSuccessStatusThrowsWithoutLeakingKey() {
        StubProvider provider = new StubProvider();
        provider.responses.add(response(401, "{\"error\":{\"message\":\"Authentication Fails\"}}"));

        assertThatThrownBy(() -> provider.generate(CHAT))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("401")
                .hasMessageNotContaining("sk-test");
    }

    @Test
    void blankContentThrows() {
        StubProvider provider = new StubProvider();
        provider.responses.add(response(200, "{\"choices\":[]}"));

        assertThatThrownBy(() -> provider.generate(CHAT))
                .isInstanceOf(IllegalStateException.class);
    }
}
