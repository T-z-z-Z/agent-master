# DeepSeek 模型接入设计（演示用）

- 日期：2026-12-09
- 状态：待确认
- 相关模块：AI 模型网关（`backend/src/main/java/com/chengming/med/integration/ai/`、`service/AiGatewayService.java`）

## 1. 背景与目标

当前所有 AI 场景（问诊多轮对话、症状分析、健康咨询、辅助诊断、病历草稿、知识分类）都由 `MockAiProvider` 返回本地模板内容，不访问网络。目标是接入 DeepSeek，让演示时回答由真实模型生成。

成功标准：

- 配置 `AI_PROVIDER=deepseek` 且提供 API Key 后，问诊、分析、健康咨询等回答来自 DeepSeek。
- 没配 Key、断网、超时、限流或模型返回异常时，流程不中断：网关先回落到 Mock 内容，再退回各业务预置兜底文案，并在响应与 `model_call_log` 中标记 `degraded`。
- 不引入新的第三方依赖，不改数据库表结构，不改前端。
- 密钥只存在于 `backend/.env`（已被 `.gitignore` 忽略），不进入代码、日志或 git。

## 2. 非目标

- 不做密钥托管、管理端在线配置 Key、限流、计费统计。
- 不实现流式输出（现有前端是一次请求 + 完整响应，保持不变）。
- 不重构提示词模板体系，不修正 `prompt_template.task_type` 与代码调用类型不一致的历史问题。
- 不支持多供应商动态切换（方案 2 的内容）。

## 3. 现状与改动点

- `AiProvider` 是唯一抽象，`AiGatewayService` 负责模板渲染、超时、降级与调用日志；业务只依赖网关。
- 装配点是 `config/AiProviderConfig.java`，写死返回 `MockAiProvider`。
- `application.yml` 已有 `app.ai.provider`、`app.ai.timeout-ms` 配置位；`app.ai.provider` 目前只用于管理端看板展示。
- `model_config` 种子数据是 `demo-gateway / claude-demo`，管理端模型监控会按它显示模型名，需同步改为 DeepSeek。
- `model_config.timeout_ms = 15000` 对真实模型偏短，演示时容易误判超时。

## 4. 方案选择

| 方案 | 结论 |
| --- | --- |
| 1. 专用 DeepSeek 适配器 + 环境变量配置 | **采用**。改动集中、无新依赖、复用现有降级链路，符合演示目标 |
| 2. 通用 OpenAI 兼容适配器 + 管理端切换 | 放弃。需扩展配置表与管理端，演示价值低 |
| 3. Spring AI / 官方 SDK | 放弃。Spring Boot 4.0.1 下兼容性需额外验证，风险大于收益 |

## 5. 详细设计

### 5.1 DeepSeekAiProvider

新增 `integration/ai/DeepSeekAiProvider.java`，实现 `AiProvider`：

- 使用 JDK 内置 `java.net.http.HttpClient`，`POST {baseUrl}/chat/completions`，`Authorization: Bearer <key>`，OpenAI 兼容请求体。
- 请求体：`model`、`messages`、`temperature`、`max_tokens`、`reasoning_effort: none`，JSON 任务额外带 `response_format: {"type":"json_object"}`。关闭思考模式可避免小 `max_tokens` 下只返回 `reasoning_content`、正文为空。
- 响应解析：取 `choices[0].message.content`；为空、非 2xx、网络异常、超时统一抛异常，由网关降级。
- HTTP 客户端超时 25s（`DEEPSEEK_TIMEOUT_MS`），小于网关 30s 超时，保证由网关掌握降级决策。
- 便于测试：把实际 HTTP 发送抽成可覆盖的方法（或用可注入的 `HttpClient`），单元测试不访问网络。

模型名可配（`DEEPSEEK_MODEL`，默认 `deepseek-flash`）。2026-12-09 用真实 Key 验证账号可用模型为 `deepseek-flash` 与 `deepseek-v4-pro`，默认选 `deepseek-flash`；如账号可用模型变化，改这一项即可。

### 5.2 配置与装配

`application.yml` 新增：

```yaml
app:
  ai:
    provider: ${AI_PROVIDER:mock}
    timeout-ms: ${AI_TIMEOUT_MS:5000}
    deepseek:
      base-url: ${DEEPSEEK_BASE_URL:https://api.deepseek.com}
      api-key: ${DEEPSEEK_API_KEY:}
      model: ${DEEPSEEK_MODEL:deepseek-flash}
      timeout-ms: ${DEEPSEEK_TIMEOUT_MS:25000}
```

`AiProviderConfig` 按以下规则装配：

- `AI_PROVIDER=deepseek` 且 Key 非空 → 返回 `DeepSeekAiProvider`；
- `AI_PROVIDER=deepseek` 但 Key 为空 → 记 WARN，回退 `MockAiProvider`，应用照常启动；
- 其他情况（默认 `mock`）→ `MockAiProvider`，与现状一致。

`backend/.env.example` 增加上述变量的注释说明；真实 Key 由使用者填入 `backend/.env`。

### 5.3 提示词组装

- 系统提示词按 `taskType` 内置在适配器（问诊追问、症状分析、健康科普、用药、报告解读、辅助诊断、病历草稿、知识分类），并强调不确诊、中文、简洁。
- 用户消息 = 业务传入的 `userPrompt` + 上下文 JSON（来自 `AiCallRequest.context`），避免业务方重复拼装。
- 多轮问诊：在 `ConsultationService.sendMessage` 的 `context` 中增加最近对话记录（`conversationHistory`，患者/助手按顺序拼接），让真实模型能根据历史追问。其他场景上下文保持现状。

### 5.4 结构化输出

- `consultation_analysis`、`medical_record_draft` 使用 JSON 模式，并在提示词中明确要求输出 JSON 对象。
- 适配器解析校验返回内容：不是合法 JSON 时，追加一条“只输出 JSON，不要解释”的修复请求重试一次；仍失败则抛异常，让网关回落到 Mock（Mock 返回的是合法 JSON，业务可继续）。
- 业务侧现有 `JsonUtil.readObject` 解析与兜底逻辑不变。

### 5.5 失败降级（网关改动）

`AiGatewayService` 注入 `MockAiProvider` 作为次级实现。调用失败时：

1. 用同一请求再调一次 Mock；成功则返回 Mock 内容，`degraded=true`，`model_call_log` 记 `degraded` 并写入失败原因；
2. Mock 也失败（如演示用 `simulateFailure` 场景）→ 返回业务预置兜底文案。

成功路径、超时、日志字段口径保持不变。现有 `AiGatewayServiceTest` 需同步构造函数签名。

### 5.6 超时与演示数据对齐

- `docs/design/db/init_data.sql` 的 `model_config` 行改为 `deepseek / deepseek-flash`，`timeout_ms=30000`，`latency_threshold_ms=15000`。
- 为已初始化的本地库提供一次性 SQL（更新同一行），避免管理端仍显示 `claude-demo` 或误报延迟告警。
- 种子里的 100 条 `model_call_log` 保留，作为演示数据。

### 5.7 安全

- 只从环境变量/`.env` 读取 Key，不写入数据库、不返回给前端、不打印到日志。
- 错误日志只记录状态码与截断后的响应体（DeepSeek 不会回显 Key）。
- `.env` 已在 `.gitignore` 中；`.env.example` 只放占位说明。

## 6. 改动清单

后端：

- 新增 `integration/ai/DeepSeekAiProvider.java`
- 修改 `config/AiProviderConfig.java`（按配置选择实现）
- 修改 `service/AiGatewayService.java`（失败时回落 Mock）
- 修改 `service/ConsultationService.java`（问诊上下文带上最近对话）
- 修改 `resources/application.yml`、`backend/.env.example`
- 新增/修改测试：`DeepSeekAiProviderTest`、`AiProviderConfigTest`（如需要）、更新 `AiGatewayServiceTest`、`ConsultationServiceTest` 中相关断言

数据与文档：

- `docs/design/db/init_data.sql`：模型配置行
- 提供一次性更新 SQL（写入设计/实施说明）
- `backend/README.md`：模型接入说明从“仅 Mock”改为“Mock / DeepSeek 可切换”
- `CLAUDE.md` 的“已知缺口”同步更新（按文档复核流程交你确认）

不涉及：前端、数据库表结构、API 契约。

## 7. 验证方案

1. `./mvnw test` 全量通过（原有 92 个 + 新增）。
2. 单元测试覆盖：请求体构造、响应解析、非 2xx/超时异常、JSON 修复重试、无 Key 时回退 Mock、网关 Mock 回落。
3. 真实调用冒烟（需要你把 Key 写入 `backend/.env`，不要发到会话里）：
   - 设置 `AI_PROVIDER=deepseek`，重启后端；
   - 用 `patient@demo` 登录，走一次健康咨询或问诊对话，确认回答为模型生成、`model_call_log` 状态 `success`、管理端模型监控显示 DeepSeek；
   - 临时使用错误 Key 验证 `degraded` 回落，流程不中断。
4. 前端回归：现有页面无需改动，确认降级提示正常展示。

## 8. 风险与边界

- **模型命名变化**：DeepSeek 模型别名可能迁移到 v4 系列，模型名可配，冒烟时按实际可用模型为准。
- **延迟**：真实调用通常 2–10s，演示可能比现在“慢很多”；已在超时和阈值上留余量。
- **费用与额度**：演示调用量小，但 Key 余额耗尽会触发降级；管理端调用日志可直接看到失败原因。
- **JSON 稳定性**：已加一次修复重试 + Mock 回落，最坏情况是显示演示内容并标记降级。
