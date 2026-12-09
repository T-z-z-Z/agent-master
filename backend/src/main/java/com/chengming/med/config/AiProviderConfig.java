package com.chengming.med.config;

import com.chengming.med.integration.ai.AiProvider;
import com.chengming.med.integration.ai.DeepSeekAiProvider;
import com.chengming.med.integration.ai.MockAiProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;


/**
 * 模型供应商装配。默认使用 Mock 演示实现；配置 AI_PROVIDER=deepseek 且提供
 * DEEPSEEK_API_KEY 时切换为真实 DeepSeek，业务代码无需改动。
 */
@Configuration
public class AiProviderConfig {

    private static final Logger log = LoggerFactory.getLogger(AiProviderConfig.class);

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
            log.warn("AI_PROVIDER=deepseek 但 DEEPSEEK_API_KEY 为空，回退到 MockAiProvider");
        }
        return mockAiProvider;
    }
}
