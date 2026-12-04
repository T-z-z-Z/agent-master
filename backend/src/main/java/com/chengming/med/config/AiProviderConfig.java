package com.chengming.med.config;

import com.chengming.med.integration.ai.AiProvider;
import com.chengming.med.integration.ai.MockAiProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;


/**
 * 模型供应商装配。当前仅接入演示模式；接入真实供应商时替换该 Bean 即可，业务代码无需改动。
 */
@Configuration
public class AiProviderConfig {

    @Bean
    public AiProvider aiProvider(MockAiProvider mockAiProvider) {
        return mockAiProvider;
    }
}
