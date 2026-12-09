package com.chengming.med.service;

import com.chengming.med.domain.ai.ModelConfigRow;
import com.chengming.med.domain.ai.PromptTemplateRow;
import com.chengming.med.dto.ai.AiCallRequest;
import com.chengming.med.dto.ai.AiCallResult;
import com.chengming.med.integration.ai.AiProvider;
import com.chengming.med.integration.ai.MockAiProvider;
import com.chengming.med.repository.AiGatewayRepository;
import java.time.LocalDateTime;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;


/**
 * 统一模型网关：模板选择、超时控制、失败降级与调用留痕。
 * 业务模块只能通过本服务调用模型，确保监控口径唯一。
 */
@Service
public class AiGatewayService {

    private static final Logger log = LoggerFactory.getLogger(AiGatewayService.class);
    private static final ExecutorService EXECUTOR = Executors.newVirtualThreadPerTaskExecutor();
    private static final String GENERIC_FALLBACK = "演示模式：AI 服务暂时不可用，已为您保留当前流程，请稍后重试或直接提交医生复核。";

    private final AiProvider aiProvider;
    private final MockAiProvider fallbackProvider;
    private final AiGatewayRepository repository;
    private final int defaultTimeoutMs;

    public AiGatewayService(AiProvider aiProvider,
                            MockAiProvider fallbackProvider,
                            AiGatewayRepository repository,
                            @Value("${app.ai.timeout-ms:5000}") int defaultTimeoutMs) {
        this.aiProvider = aiProvider;
        this.fallbackProvider = fallbackProvider;
        this.repository = repository;
        this.defaultTimeoutMs = defaultTimeoutMs;
    }

    public AiCallResult call(AiCallRequest request) {
        LocalDateTime startedAt = LocalDateTime.now();
        long startNanos = System.nanoTime();
        String fallback = request.fallbackContent() == null || request.fallbackContent().isBlank()
                ? GENERIC_FALLBACK : request.fallbackContent();

        ModelConfigRow model = null;
        PromptTemplateRow prompt = null;
        try {
            model = repository.findDefaultModel();
            prompt = repository.findActivePrompt(request.taskType());
        } catch (RuntimeException ex) {
            log.warn("读取模型配置失败，使用默认参数: {}", ex.getMessage());
        }

        int timeoutMs = model == null || model.timeoutMs() <= 0 ? defaultTimeoutMs : model.timeoutMs();
        AiCallRequest effective = new AiCallRequest(
                request.scene(), request.taskType(), request.bizType(), request.bizId(),
                renderPrompt(prompt, request.userPrompt()), fallback, request.context());

        try {
            Future<String> future = EXECUTOR.submit(() -> aiProvider.generate(effective));
            String content = future.get(timeoutMs, TimeUnit.MILLISECONDS);
            if (content == null || content.isBlank()) {
                throw new IllegalStateException("模型返回为空");
            }
            long latency = elapsedMs(startNanos);
            Long logId = safeLog(request, model, prompt, startedAt, latency, "success", false,
                    effective.userPrompt(), content, null);
            return new AiCallResult(content, false, modelName(model), logId, latency);
        } catch (TimeoutException ex) {
            return degrade(request, model, prompt, startedAt, startNanos, fallback, "模型调用超时", effective);
        } catch (Exception ex) {
            return degrade(request, model, prompt, startedAt, startNanos, fallback,
                    ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage(), effective);
        }
    }

    private AiCallResult degrade(AiCallRequest request, ModelConfigRow model, PromptTemplateRow prompt,
                                 LocalDateTime startedAt, long startNanos, String fallback, String reason,
                                 AiCallRequest effective) {
        long latency = elapsedMs(startNanos);
        log.warn("AI 调用降级 scene={} task={} reason={}", request.scene(), request.taskType(), reason);
        String content = fallback;
        try {
            String mockContent = fallbackProvider.generate(effective);
            if (mockContent != null && !mockContent.isBlank()) {
                content = mockContent;
            }
        } catch (RuntimeException ex) {
            log.warn("Mock 回落失败: {}", ex.getMessage());
        }
        Long logId = safeLog(request, model, prompt, startedAt, latency, "degraded", true,
                request.userPrompt(), content, reason);
        return new AiCallResult(content, true, modelName(model), logId, latency);
    }

    private Long safeLog(AiCallRequest request, ModelConfigRow model, PromptTemplateRow prompt,
                         LocalDateTime startedAt, long latency, String status, boolean degraded,
                         String input, String output, String error) {
        try {
            int promptTokens = estimateTokens(input);
            int completionTokens = estimateTokens(output);
            return repository.insertCallLog(
                    request.scene(), request.taskType(),
                    model == null ? null : model.id(),
                    prompt == null ? null : prompt.id(),
                    startedAt, LocalDateTime.now(), (int) latency, status, degraded,
                    promptTokens, completionTokens, promptTokens + completionTokens,
                    request.bizType(), request.bizId(), digest(input), digest(output), truncate(error, 512));
        } catch (RuntimeException ex) {
            log.error("写入模型调用日志失败", ex);
            return null;
        }
    }

    private String renderPrompt(PromptTemplateRow prompt, String input) {
        if (prompt == null || prompt.userPromptTemplate() == null) {
            return input;
        }
        return prompt.userPromptTemplate()
                .replace("{{input}}", input == null ? "" : input)
                .replace("${input}", input == null ? "" : input);
    }

    private int estimateTokens(String text) {
        return text == null || text.isBlank() ? 0 : Math.max(1, text.length() / 2);
    }

    private String digest(String text) {
        if (text == null) {
            return null;
        }
        String oneLine = text.replaceAll("\\s+", " ").trim();
        return truncate(oneLine, 500);
    }

    private String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }

    private long elapsedMs(long startNanos) {
        return Math.max(0, (System.nanoTime() - startNanos) / 1_000_000);
    }

    private String modelName(ModelConfigRow model) {
        return model == null ? "mock-demo" : model.modelName();
    }
}
