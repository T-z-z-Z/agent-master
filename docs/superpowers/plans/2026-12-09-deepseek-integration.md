# DeepSeek 模型接入实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 在演示环境下把 AI 调用从 MockAiProvider 切换到真实 DeepSeek，同时保留失败回落，保证没 Key、断网、超时或返回异常时流程不中断。

**Architecture:** 新增一个基于 JDK HttpClient 的 `DeepSeekAiProvider`，由 `AiProviderConfig` 按 `AI_PROVIDER` 与 Key 是否配置来选择；`AiGatewayService` 在调用失败时先回落 Mock，再退回业务预置兜底；问诊对话把最近历史带入模型上下文。

**Tech Stack:** Java 23、Spring Boot 4.0.1、Spring JDBC、Jackson 3（`tools.jackson`）、JDK `java.net.http.HttpClient`、JUnit 6 + Mockito 5 + AssertJ。

**Spec:** `docs/superpowers/specs/2026-12-09-deepseek-integration-design.md`

## Global Constraints

- 不新增第三方依赖；HTTP 调用只用 JDK 自带 `java.net.http.HttpClient`。
- API Key 只从环境变量 / `backend/.env` 读取，不写入数据库、不返回前端、不打印日志、不提交仓库。
- 不改数据库表结构、不改前端代码、不改 API 契约。
- 默认 `AI_PROVIDER=mock`；`AI_PROVIDER=deepseek` 但 Key 为空时回落 Mock 并允许应用正常启动。
- DeepSeek 调用失败、超时或返回空内容时：先回落 Mock，`degraded=true`，`model_call_log.status=degraded`；Mock 也失败才用业务兜底文案。
- 网关超时 30s（`model_config.timeout_ms`），HTTP 客户端超时 25s，保证降级决策在网关。
- 系统提示词用中文，明确不给出确诊结论；JSON 任务的提示词必须包含 "JSON" 字样。
- 每个提交信息说明“为什么改”，并以下行结尾：`Co-Authored-By: Claude Code <noreply@anthropic.com>`。
- 文档改动按 `CLAUDE.md` 要求先自查、再交用户复核，确认后才提交。

## Review Focus

1. **Key 错误或过期（401）**：应用必须照常返回回答（Mock 回落）而不是 500——Task 1 的 `nonSuccessStatusThrowsWithoutLeakingKey`、Task 3 的 `failureFallsBackToMockContent`，Task 6 用错误 Key 冒烟。
2. **模型对分析类请求返回非 JSON**：只修复一次，仍失败则回落 Mock 的合法 JSON——Task 1 的 `repairsInvalidJsonOnce`、`invalidJsonAfterRepairThrows`。
3. **模型长时间无响应**：请求在超时内被截断并降级，不阻塞问诊——Task 3 的 `timeoutFallsBackWithoutBlockingFlow`。
4. **配置了 deepseek 但没给 Key**：应用能启动并退回 Mock——Task 2 的 `deepseekWithoutKeyFallsBackToMock`。
5. **多轮对话上下文**：最近对话按时间顺序进入上下文，最多 20 条，避免模型重复追问或上下文无限膨胀——Task 4 的 `sendMessageIncludesRecentHistoryInContext`、`conversationHistoryIsCappedToLastTwentyMessages`。
6. **Key 泄漏**：错误信息与提交中不出现 Key——Task 1 的 `nonSuccessStatusThrowsWithoutLeakingKey` 与全局约束。

---

### Task 1: DeepSeekAiProvider 请求构造、响应解析与 JSON 修复

**Files:**
- Create: `backend/src/main/java/com/chengming/med/integration/ai/DeepSeekAiProvider.java`
- Test: `backend/src/test/java/com/chengming/med/integration/ai/DeepSeekAiProviderTest.java`

**Interfaces:**
- Consumes: `AiProvider`、`AiCallRequest`（`taskType()`、`userPrompt()`、`context()`）、`com.chengming.med.util.JsonUtil`。
- Produces（Task 2 与测试依赖）:
  - `public DeepSeekAiProvider(String baseUrl, String apiKey, String model, int timeoutMs)`
  - `public String generate(AiCallRequest request) throws Exception`
  - `String buildRequestBody(AiCallRequest request, boolean jsonMode, String extraInstruction)`（包级可见）
  - `String systemPrompt(String taskType)`（包级可见）
  - `String userContent(AiCallRequest request)`（包级可见）
  - `String extractContent(String responseBody)`（包级可见）
  - `protected HttpResponse<String> send(HttpRequest request) throws IOException, InterruptedException`

- [ ] **Step 1: 写失败的测试**

创建测试，`StubProvider` 覆盖 `send` 返回预置响应，`ok()`/`status()` 用 Mockito mock `HttpResponse<String>`：

```java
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
```

- [ ] **Step 2: 运行测试，确认失败**

Run: `cd backend && ./mvnw -Dtest=DeepSeekAiProviderTest test`
Expected: 编译失败，`DeepSeekAiProvider` 不存在。

- [ ] **Step 3: 实现 `DeepSeekAiProvider`**

要点：
- 构造函数保存 `baseUrl`（去掉末尾 `/`）、`apiKey`、`model`、`timeoutMs`；`HttpClient` 设 10s 连接超时。
- `generate`：判断 `JSON_TASKS = Set.of("consultation_analysis", "medical_record_draft")`；先按 `jsonMode` 调一次；JSON 任务校验失败后追加指令 `"上一次输出不是合法 JSON。请只输出 JSON 对象，不要任何解释、不要 Markdown 代码块。"` 再调一次；仍非法抛 `IllegalStateException("模型未返回合法 JSON")`。
- `buildRequestBody`：`model`、`messages`（system + user）、`temperature=0.4`、`max_tokens=1200`；`jsonMode` 时加 `response_format={"type":"json_object"}`。用 `LinkedHashMap` 组装，`JsonUtil.write` 序列化。
- `userContent`：业务 `userPrompt` + `"\n\n上下文（JSON）：\n"` + `JsonUtil.write(context 去掉 simulateFailure)`。
- 系统提示词（`systemPrompt`）按 taskType 返回以下原文，未知类型用默认句：
  - `consultation_chat`：`你是澄明医疗的智能问诊助手。根据患者主诉和对话历史，用简短、共情的中文继续追问，收集症状持续时间、严重程度、伴随症状、既往史、用药与过敏史。只做信息采集与科普，不给确诊结论，不推荐处方药。`
  - `consultation_analysis`：`你是临床辅助分析助手。根据问诊信息输出 JSON 对象，字段：summary、analysis、advice、suggestedDepartmentCode、urgency、riskLevel、symptomCategory、careAdvice、visitSignals。suggestedDepartmentCode 只能取 general、respiratory、cardiology、dermatology、pediatrics、ent。riskLevel 只能取 low、medium、high。只输出 JSON，不要解释。`
  - `health_disease`：`你是健康科普助手。用通俗中文回答疑问，优先依据提供的知识库内容，不提供个体化诊疗与处方。`
  - `health_medication`：`你是用药科普助手。只提供通用安全原则，不给出个体化剂量与处方，提醒遵医嘱。`
  - `health_report`：`你是检查报告解读助手。结合报告信息解释常见指标含义，提示复查或就医，不作诊断。`
  - `diagnosis_support`：`你是医生辅助诊断助手。结合症状、风险等级与相似病例给出鉴别方向和检查建议，仅供医生参考，不替代临床判断。`
  - `medical_record_draft`：`你是病历书写助手。根据问诊信息输出 JSON 对象，字段：chiefComplaint、presentIllness、diagnosisOpinion、medicalAdvice。只输出 JSON，不要解释。`
  - `knowledge_classify`：`你是知识库分类助手。根据文档标题与内容，只输出一个分类名称。`
  - 默认：`你是澄明医疗的 AI 助手。用简短中文回答，内容仅作健康科普，不能替代医生面诊。`
- `send`：`HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions")).timeout(Duration.ofMillis(timeoutMs))`，头 `Content-Type: application/json`、`Authorization: Bearer <key>`，`POST(BodyPublishers.ofString(body, UTF_8))`；`send` 方法执行 `httpClient.send(request, BodyHandlers.ofString(UTF_8))`。
- 响应处理：非 2xx 抛 `IllegalStateException("DeepSeek 调用失败：HTTP " + status + " " + 截断 200 字的 body)`；`extractContent` 取 `choices[0].message.content`，缺失或空白抛异常。异常信息中不得包含 Key。
- `isValidJson`：`new tools.jackson.databind.ObjectMapper().readValue(text, Map.class)` 成功即合法。

- [ ] **Step 4: 运行测试，确认通过**

Run: `cd backend && ./mvnw -Dtest=DeepSeekAiProviderTest test`
Expected: 6 个测试全部通过。

- [ ] **Step 5: 提交**

```bash
git add backend/src/main/java/com/chengming/med/integration/ai/DeepSeekAiProvider.java \
        backend/src/test/java/com/chengming/med/integration/ai/DeepSeekAiProviderTest.java
git commit -m "feat: add DeepSeek provider with JSON repair and safe errors

The demo needs real model answers without giving up the offline path;
the provider keeps request building, response parsing and one JSON
repair attempt self-contained so the gateway stays provider-agnostic."
```

---

### Task 2: 按配置装配 DeepSeek 或 Mock

**Files:**
- Modify: `backend/src/main/java/com/chengming/med/config/AiProviderConfig.java`
- Modify: `backend/src/main/resources/application.yml`
- Modify: `backend/.env.example`
- Test: `backend/src/test/java/com/chengming/med/config/AiProviderConfigTest.java`

**Interfaces:**
- Consumes: `DeepSeekAiProvider`（Task 1 构造函数）、`MockAiProvider`。
- Produces: Bean 方法 `AiProvider aiProvider(MockAiProvider mockAiProvider, String provider, String baseUrl, String apiKey, String model, int timeoutMs)`，供 Spring 注入。

- [ ] **Step 1: 写失败的测试**

```java
package com.chengming.med.config;

import com.chengming.med.integration.ai.AiProvider;
import com.chengming.med.integration.ai.DeepSeekAiProvider;
import com.chengming.med.integration.ai.MockAiProvider;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AiProviderConfigTest {

    private final AiProviderConfig config = new AiProviderConfig();
    private final MockAiProvider mock = new MockAiProvider();

    @Test
    void defaultsToMock() {
        assertThat(config.aiProvider(mock, "mock",
                "https://api.deepseek.com", "", "deepseek-flash", 25000))
                .isSameAs(mock);
    }

    @Test
    void selectsDeepSeekWhenConfiguredAndKeyPresent() {
        AiProvider provider = config.aiProvider(mock, "deepseek",
                "https://api.deepseek.com", "sk-test", "deepseek-flash", 25000);

        assertThat(provider).isInstanceOf(DeepSeekAiProvider.class);
    }

    @Test
    void deepseekWithoutKeyFallsBackToMock() {
        assertThat(config.aiProvider(mock, "deepseek",
                "https://api.deepseek.com", "  ", "deepseek-flash", 25000))
                .isSameAs(mock);
    }
}
```

- [ ] **Step 2: 运行测试，确认失败**

Run: `cd backend && ./mvnw -Dtest=AiProviderConfigTest test`
Expected: 编译失败，方法参数不匹配。

- [ ] **Step 3: 实现装配与配置**

`AiProviderConfig`：

```java
@Bean
public AiProvider aiProvider(MockAiProvider mockAiProvider,
                             @Value("${app.ai.provider:mock}") String provider,
                             @Value("${app.ai.deepseek.base-url:https://api.deepseek.com}") String baseUrl,
                             @Value("${app.ai.deepseek.api-key:}") String apiKey,
                             @Value("${app.ai.deepseek.model:deepseek-flash}") String model,
                             @Value("${app.ai.deepseek.timeout-ms:25000}") int timeoutMs) {
    if ("deepseek".equalsIgnoreCase(provider) && apiKey != null && !apiKey.isBlank()) {
        return new DeepSeekAiProvider(baseUrl, apiKey, model, timeoutMs);
    }
    if ("deepseek".equalsIgnoreCase(provider)) {
        LoggerFactory.getLogger(AiProviderConfig.class)
                .warn("AI_PROVIDER=deepseek 但 DEEPSEEK_API_KEY 为空，回退到 MockAiProvider");
    }
    return mockAiProvider;
}
```

`application.yml` 的 `app.ai` 下新增：

```yaml
    deepseek:
      base-url: ${DEEPSEEK_BASE_URL:https://api.deepseek.com}
      api-key: ${DEEPSEEK_API_KEY:}
      model: ${DEEPSEEK_MODEL:deepseek-flash}
      timeout-ms: ${DEEPSEEK_TIMEOUT_MS:25000}
```

`backend/.env.example` 追加：

```
# AI 模型：mock=离线演示（默认），deepseek=真实调用
AI_PROVIDER=mock
# DeepSeek（AI_PROVIDER=deepseek 时必填；Key 不要提交到仓库）
# DEEPSEEK_API_KEY=sk-your-key
# DEEPSEEK_BASE_URL=https://api.deepseek.com
# DEEPSEEK_MODEL=deepseek-flash
# DEEPSEEK_TIMEOUT_MS=25000
```

- [ ] **Step 4: 运行测试，确认通过**

Run: `cd backend && ./mvnw -Dtest=AiProviderConfigTest test`
Expected: 3 个测试通过。

- [ ] **Step 5: 提交**

```bash
git add backend/src/main/java/com/chengming/med/config/AiProviderConfig.java \
        backend/src/main/resources/application.yml backend/.env.example \
        backend/src/test/java/com/chengming/med/config/AiProviderConfigTest.java
git commit -m "feat: select DeepSeek provider from env with mock fallback

Switching providers must stay opt-in so the project still runs without
an API key; the config only picks DeepSeek when both the flag and key
are present and warns otherwise."
```

---

### Task 3: 网关失败时回落 Mock

**Files:**
- Modify: `backend/src/main/java/com/chengming/med/service/AiGatewayService.java`
- Test: `backend/src/test/java/com/chengming/med/service/AiGatewayServiceTest.java`

**Interfaces:**
- Consumes: `MockAiProvider` 作为次级实现；`AiCallRequest`、`AiCallResult`、`AiGatewayRepository` 不变。
- Produces: 构造函数变为 `AiGatewayService(AiProvider aiProvider, MockAiProvider fallbackProvider, AiGatewayRepository repository, int defaultTimeoutMs)`；`AiGatewayService.call` 行为不变，失败时先尝试 `fallbackProvider.generate(effective)`。

- [ ] **Step 1: 更新测试（先失败）**

在测试类中增加：

```java
    @Mock
    private MockAiProvider fallbackProvider;
```

把现有 5 处 `new AiGatewayService(provider, repository, timeout)` 改为 `new AiGatewayService(provider, fallbackProvider, repository, timeout)`。对断言业务兜底文案的用例（`providerFailureFallsBackAndLogsDegraded`、`timeoutFallsBackWithoutBlockingFlow`、`blankModelResponseIsTreatedAsDegraded`）加：

```java
        when(fallbackProvider.generate(any())).thenThrow(new IllegalStateException("mock off"));
```

新增两个用例：

```java
    @Test
    void failureFallsBackToMockContent() {
        AiProvider provider = req -> {
            throw new IllegalStateException("模型不可用");
        };
        when(repository.findDefaultModel()).thenReturn(null);
        when(repository.findActivePrompt(anyString())).thenReturn(null);
        when(fallbackProvider.generate(any())).thenReturn("Mock 追问：症状持续多久？");
        when(repository.insertCallLog(anyString(), anyString(), any(), any(), any(), any(), anyInt(),
                anyString(), anyBoolean(), anyInt(), anyInt(), anyInt(), any(), any(), any(), any(), any()))
                .thenReturn(77L);

        AiGatewayService service = new AiGatewayService(provider, fallbackProvider, repository, 1000);
        AiCallResult result = service.call(request("兜底"));

        assertThat(result.degraded()).isTrue();
        assertThat(result.content()).isEqualTo("Mock 追问：症状持续多久？");
        verify(repository).insertCallLog(eq("consultation"), eq("consultation_chat"), any(), any(),
                any(), any(), anyInt(), eq("degraded"), eq(true), anyInt(), anyInt(), anyInt(),
                eq("consultation"), eq(1L), any(), any(), any());
    }

    @Test
    void cannedFallbackUsedWhenMockAlsoFails() {
        AiProvider provider = req -> {
            throw new IllegalStateException("模型不可用");
        };
        when(repository.findDefaultModel()).thenReturn(null);
        when(repository.findActivePrompt(anyString())).thenReturn(null);
        when(fallbackProvider.generate(any())).thenThrow(new IllegalStateException("mock off"));
        when(repository.insertCallLog(anyString(), anyString(), any(), any(), any(), any(), anyInt(),
                anyString(), anyBoolean(), anyInt(), anyInt(), anyInt(), any(), any(), any(), any(), any()))
                .thenReturn(78L);

        AiGatewayService service = new AiGatewayService(provider, fallbackProvider, repository, 1000);
        AiCallResult result = service.call(request("业务兜底"));

        assertThat(result.degraded()).isTrue();
        assertThat(result.content()).isEqualTo("业务兜底");
    }
```

- [ ] **Step 2: 运行测试，确认失败**

Run: `cd backend && ./mvnw -Dtest=AiGatewayServiceTest test`
Expected: 编译失败，构造函数参数不匹配。

- [ ] **Step 3: 实现回落**

修改构造参数并保存 `fallbackProvider`；把 `degrade` 签名加上 `AiCallRequest effective`；在 `degrade` 内先尝试：

```java
    String content = fallback;
    try {
        String mockContent = fallbackProvider.generate(effective);
        if (mockContent != null && !mockContent.isBlank()) {
            content = mockContent;
        }
    } catch (RuntimeException ex) {
        log.warn("Mock 回落失败: {}", ex.getMessage());
    }
```

随后用 `content` 写 `safeLog(..., "degraded", true, request.userPrompt(), content, reason)` 并返回 `new AiCallResult(content, true, modelName(model), logId, latency)`。

- [ ] **Step 4: 运行测试，确认通过**

Run: `cd backend && ./mvnw -Dtest=AiGatewayServiceTest test`
Expected: 7 个测试全部通过。

- [ ] **Step 5: 提交**

```bash
git add backend/src/main/java/com/chengming/med/service/AiGatewayService.java \
        backend/src/test/java/com/chengming/med/service/AiGatewayServiceTest.java
git commit -m "feat: fall back to mock answers when the provider fails

A live model outage or bad key must not break the demo; the gateway now
retries the request against the mock provider and only then uses the
business fallback copy, keeping the degraded flag and call log honest."
```

---

### Task 4: 问诊上下文带入最近对话

**Files:**
- Modify: `backend/src/main/java/com/chengming/med/service/ConsultationService.java`
- Test: `backend/src/test/java/com/chengming/med/service/ConsultationServiceTest.java`

**Interfaces:**
- Consumes: `ConsultationRepository.listMessages(long) -> List<MessageRow>`（`senderType()`、`content()`）。
- Produces: `sendMessage` 的 `context` 新增键 `conversationHistory`（字符串，最多最近 20 条，格式 `患者：...\n助手：...\n`）；`analyze` 的 `userPrompt` 改为纯指令，不再拼接 `Map.toString()`。

- [ ] **Step 1: 写失败的测试**

在 `ConsultationServiceTest` 中新增：

```java
    @Test
    void sendMessageIncludesRecentHistoryInContext() {
        when(repository.find(5)).thenReturn(row("in_progress", "low", null, null, null, 1L, 2));
        when(repository.countMessagesBySender(5, "patient")).thenReturn(1);
        when(repository.nextSequence(5)).thenReturn(2, 3);
        when(repository.findSymptom(5)).thenReturn(symptom(true, true, false));
        when(repository.listMessages(5)).thenReturn(List.of(
                new MessageRow(1, "patient", 10L, "text", "咳嗽三天", 1, LocalDateTime.now()),
                new MessageRow(2, "ai", null, "text", "请问有发热吗？", 2, LocalDateTime.now()),
                new MessageRow(3, "patient", 10L, "text", "最近有点发热", 3, LocalDateTime.now())));
        when(aiGateway.call(any())).thenReturn(new AiCallResult("请继续补充体温", false, "deepseek-flash", 1L, 10));
        when(repository.find(5)).thenReturn(row("in_progress", "low", null, null, null, 1L, 3));

        service.sendMessage(5, "最近有点发热");

        org.mockito.ArgumentCaptor<com.chengming.med.dto.ai.AiCallRequest> captor =
                org.mockito.ArgumentCaptor.forClass(com.chengming.med.dto.ai.AiCallRequest.class);
        verify(aiGateway).call(captor.capture());
        String history = captor.getValue().contextString("conversationHistory", "");
        assertThat(history).contains("患者：咳嗽三天");
        assertThat(history).contains("助手：请问有发热吗？");
        assertThat(history).contains("患者：最近有点发热");
        assertThat(history.indexOf("咳嗽三天")).isLessThan(history.indexOf("最近有点发热"));
    }

    @Test
    void conversationHistoryIsCappedToLastTwentyMessages() {
        List<MessageRow> messages = new java.util.ArrayList<>();
        for (int i = 0; i < 25; i++) {
            messages.add(new MessageRow(i + 1, "patient", 10L, "text", "消息" + i, i + 1, LocalDateTime.now()));
        }
        when(repository.find(5)).thenReturn(row("in_progress", "low", null, null, null, 1L, 2));
        when(repository.countMessagesBySender(5, "patient")).thenReturn(1);
        when(repository.nextSequence(5)).thenReturn(26, 27);
        when(repository.findSymptom(5)).thenReturn(symptom(true, true, false));
        when(repository.listMessages(5)).thenReturn(messages);
        when(aiGateway.call(any())).thenReturn(new AiCallResult("继续", false, "deepseek-flash", 1L, 10));
        when(repository.find(5)).thenReturn(row("in_progress", "low", null, null, null, 1L, 3));

        service.sendMessage(5, "补充一句");

        org.mockito.ArgumentCaptor<com.chengming.med.dto.ai.AiCallRequest> captor =
                org.mockito.ArgumentCaptor.forClass(com.chengming.med.dto.ai.AiCallRequest.class);
        verify(aiGateway).call(captor.capture());
        String history = captor.getValue().contextString("conversationHistory", "");
        assertThat(history).doesNotContain("消息0");
        assertThat(history).contains("消息24");
    }
```

- [ ] **Step 2: 运行测试，确认失败**

Run: `cd backend && ./mvnw -Dtest=ConsultationServiceTest test`
Expected: 新用例失败，`conversationHistory` 为空。

- [ ] **Step 3: 实现上下文与指令调整**

在 `sendMessage` 构建 `context` 后加入：

```java
        context.put("conversationHistory", conversationHistory(id));
```

新增私有方法：

```java
    private String conversationHistory(long consultationId) {
        List<MessageRow> messages = repository.listMessages(consultationId);
        int from = Math.max(0, messages.size() - 20);
        StringBuilder text = new StringBuilder();
        for (int i = from; i < messages.size(); i++) {
            MessageRow message = messages.get(i);
            text.append("patient".equals(message.senderType()) ? "患者：" : "助手：")
                    .append(message.content()).append('\n');
        }
        return text.toString();
    }
```

把 `analyze` 中的：

```java
                "请基于以下问诊信息生成结构化症状分析与就诊建议：" + context,
```

改为：

```java
                "请基于以下问诊信息生成结构化症状分析与就诊建议。",
```

（上下文由 DeepSeek provider 统一附加，避免 `Map.toString()` 重复拼接。）

- [ ] **Step 4: 运行测试，确认通过**

Run: `cd backend && ./mvnw -Dtest=ConsultationServiceTest test`
Expected: 全部通过（含原有用例）。

- [ ] **Step 5: 提交**

```bash
git add backend/src/main/java/com/chengming/med/service/ConsultationService.java \
        backend/src/test/java/com/chengming/med/service/ConsultationServiceTest.java
git commit -m "feat: pass recent consultation history to the model

A real model cannot ask sensible follow-ups without the prior turns;
the service now caps history at the last 20 messages and leaves prompt
assembly to the provider."
```

---

### Task 5: 数据脚本与文档同步

**Files:**
- Modify: `docs/design/db/init_data.sql`（model_config 行）
- Create: `docs/design/db/update_deepseek.sql`
- Modify: `backend/README.md`（“当前限制”第一条）
- Modify: `docs/README.md`（文档索引新增设计与计划链接）
- Modify: `CLAUDE.md`（已知缺口去掉“真实模型供应商接入”）

**Interfaces:**
- Consumes: 无代码接口。
- Produces: 已初始化数据库的一次性更新脚本；模型监控显示 `deepseek / deepseek-flash`。

- [ ] **Step 1: 更新种子数据**

`docs/design/db/init_data.sql` 中该行改为：

```sql
(1,'deepseek','deepseek-flash',1,30000,0.40,1200,3.00,15000,'active','2026-09-01 11:00:00','2026-12-09 08:00:00');
```

- [ ] **Step 2: 新增一次性更新脚本**

`docs/design/db/update_deepseek.sql`：

```sql
-- 已初始化数据库的一次性更新：把默认模型从演示占位切换为 DeepSeek。
UPDATE `model_config`
SET `provider` = 'deepseek',
    `model_name` = 'deepseek-flash',
    `timeout_ms` = 30000,
    `latency_threshold_ms` = 15000,
    `updated_at` = NOW(3)
WHERE `id` = 1;
```

- [ ] **Step 3: 更新文档**

- `backend/README.md` “当前限制”第一条改为：`模型网关支持 Mock（默认）与 DeepSeek 两种实现，通过 AI_PROVIDER 与 DEEPSEEK_API_KEY 切换；Key 只放在 backend/.env。`
- `docs/README.md` “设计”列表新增：
  - `- [DeepSeek 模型接入设计](superpowers/specs/2026-12-09-deepseek-integration-design.md)`
  - `- [DeepSeek 模型接入实施计划](superpowers/plans/2026-12-09-deepseek-integration.md)`
- `CLAUDE.md` 第 10 行删除“真实模型供应商接入、”，其余缺口保留。

- [ ] **Step 4: 自查并提交用户复核**

按 `CLAUDE.md` 文档规则检查：与代码一致、无内部矛盾、无敏感信息；把修改点列给用户确认。用户确认后再提交：

```bash
git add docs/design/db/init_data.sql docs/design/db/update_deepseek.sql \
        backend/README.md docs/README.md CLAUDE.md \
        docs/superpowers/specs/2026-12-09-deepseek-integration-design.md \
        docs/superpowers/plans/2026-12-09-deepseek-integration.md
git commit -m "docs: document DeepSeek model configuration and update seed data

The model monitor must show the real provider instead of the demo
placeholder, and operators need a one-off SQL for databases that were
initialized before this change."
```

---

### Task 6: 全量测试与真实调用冒烟

**Files:**
- 无代码改动；验证与必要的小修正。

**Interfaces:**
- Consumes: Task 1–5 的全部产物。
- Produces: 测试结果与冒烟结论（写入会话汇报，不新增文档）。

- [ ] **Step 1: 全量单元测试**

Run: `cd backend && ./mvnw test`
Expected: BUILD SUCCESS，原有 92 个测试加新增测试全部通过。

- [ ] **Step 2: 应用一次性 SQL**

在项目根目录执行：

Run: `mysql -u root -p < docs/design/db/update_deepseek.sql`
Expected: `Query OK, 1 row affected`（按本地库实际情况）。

- [ ] **Step 3: 真实 Key 冒烟**

前置：用户已把 Key 写入 `backend/.env`（例如 `DEEPSEEK_API_KEY=sk-...`），并设置 `AI_PROVIDER=deepseek`、`DEEPSEEK_MODEL=deepseek-flash`。以下命令均在项目根目录执行。

1. 停止当前占用 8080 的后端进程，重新启动：`cd backend && ./mvnw spring-boot:run`。
2. 确认模型名可用（不打印 Key）：

```bash
KEY=$(grep -E '^DEEPSEEK_API_KEY=' backend/.env | cut -d= -f2- | tr -d '\r')
curl -s -H "Authorization: Bearer $KEY" https://api.deepseek.com/models
```

若返回 401 或模型不存在，根据响应把 `.env` 的 `DEEPSEEK_MODEL` 调整为账号可用模型（如 `deepseek-v4-flash`）。

3. 登录并提问（用药类问题避免命中知识库）：

```bash
TOKEN=$(curl -s -X POST http://127.0.0.1:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"patient@demo","password":"demo1234"}' \
  | sed -n 's/.*"token"[[:space:]]*:[[:space:]]*"\([^"]*\)".*/\1/p')

curl -s -X POST http://127.0.0.1:8080/api/patient/health-consultations \
  -H "Content-Type: application/json" -H "Authorization: Bearer $TOKEN" \
  -d '{"type":"medication","question":"服用阿莫西林期间需要注意哪些常见事项？"}'
```

Expected: `code:0`，`data.sourceType` 为 `ai`，`data.degraded` 为 `false`，`data.answer` 是模型生成的完整中文回答（不是固定的“关于用药…”模板）。

4. 管理端模型监控确认最近调用的模型为 `deepseek-flash`、状态 `success`（登录 `admin@demo` 打开模型监控页面）。

- [ ] **Step 4: 失败回落冒烟**

1. 临时把 `backend/.env` 的 `DEEPSEEK_API_KEY` 改成 `sk-invalid-demo`，重启后端。
2. 重新执行 Step 3 的提问。
Expected: HTTP 200，`data.degraded` 为 `true`，`data.answer` 为 Mock 的用药科普内容，服务不报 500。
3. 把 Key 改回真实值并重启后端。

- [ ] **Step 5: 前端回归**

打开 `http://127.0.0.1:5173`，用 `patient@demo` 提问一次，确认回答正常展示；失败场景下确认降级提示可见。

- [ ] **Step 6: 提交并推送**

```bash
git status --short
git add -A
git commit -m "chore: verify DeepSeek integration end to end

Confirm real calls, degraded fallback and the full test suite before
treating the integration as done."
git push origin main
```

如果推送失败，明确报告原因，不静默跳过。

---

## Self-Review

- **Spec coverage:** 设计第 5.1 → Task 1；5.2 → Task 2、Task 5；5.3 → Task 1（系统提示词）、Task 4（历史）；5.4 → Task 1；5.5 → Task 3；5.6 → Task 5；5.7 → 全局约束与 Task 1 测试；验证方案 → Task 6。
- **Step scan:** 每个代码步骤给出签名、文件与固定文案/数值；测试步骤给出断言；未写实现正文。
- **Type consistency:** `DeepSeekAiProvider` 构造函数、`buildRequestBody(request, jsonMode, extraInstruction)`、`AiGatewayService` 新构造参数、`conversationHistory` 键名在任务间一致。
- **Review Focus:** 6 条均已绑定到具体测试或用例（见上方 Review Focus 段）。
- **Proportion:** 计划与设计篇幅相当，代码块以测试为主。

## 执行偏差记录（2026-12-09）

- 真实账号的模型列表只有 `deepseek-flash` 与 `deepseek-v4-pro`，没有 `deepseek-chat`；默认模型、种子数据与一次性 SQL 均改为 `deepseek-flash`。
- 实测 `deepseek-flash` 默认开启思考，小 `max_tokens` 下可能只返回 `reasoning_content`、正文为空；请求体增加 `reasoning_effort: none`，并新增断言（`DeepSeekAiProviderTest`）固定该行为。
- 首次冒烟使用的 Key 被 DeepSeek 以 401 拒绝，确认是 Key 本身无效；换新 Key 后通过 `/models` 与聊天接口验证。
