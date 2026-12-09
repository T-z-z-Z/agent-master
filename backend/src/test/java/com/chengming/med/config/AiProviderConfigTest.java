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
