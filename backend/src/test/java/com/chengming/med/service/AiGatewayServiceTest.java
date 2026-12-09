package com.chengming.med.service;

import com.chengming.med.domain.ai.ModelConfigRow;
import com.chengming.med.domain.ai.PromptTemplateRow;
import com.chengming.med.dto.ai.AiCallRequest;
import com.chengming.med.dto.ai.AiCallResult;
import com.chengming.med.integration.ai.AiProvider;
import com.chengming.med.integration.ai.MockAiProvider;
import com.chengming.med.repository.AiGatewayRepository;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;


@ExtendWith(MockitoExtension.class)
class AiGatewayServiceTest {

    @Mock
    private AiGatewayRepository repository;

    @Mock
    private MockAiProvider fallbackProvider;

    private AiCallRequest request(String fallback) {
        return new AiCallRequest("consultation", "consultation_chat", "consultation", 1L,
                "我咳嗽三天了", fallback, Map.of("round", 1));
    }

    @Test
    void successfulCallLogsSuccessStatus() {
        AiProvider provider = req -> "请问症状持续多久了？";
        when(repository.findDefaultModel()).thenReturn(new ModelConfigRow(1, "mock", "mock-demo",
                5000, new BigDecimal("0.4"), 1200));
        when(repository.findActivePrompt("consultation_chat")).thenReturn(
                new PromptTemplateRow(3, "system", "{{input}}"));
        when(repository.insertCallLog(anyString(), anyString(), any(), any(), any(), any(), anyInt(),
                anyString(), anyBoolean(), anyInt(), anyInt(), anyInt(), any(), any(), any(), any(), any()))
                .thenReturn(88L);

        AiGatewayService service = new AiGatewayService(provider, fallbackProvider, repository, 5000);
        AiCallResult result = service.call(request("兜底"));

        assertThat(result.degraded()).isFalse();
        assertThat(result.content()).contains("持续多久");
        assertThat(result.callLogId()).isEqualTo(88L);
        verify(repository).insertCallLog(eq("consultation"), eq("consultation_chat"), eq(1L), eq(3L),
                any(), any(), anyInt(), eq("success"), eq(false), anyInt(), anyInt(), anyInt(),
                eq("consultation"), eq(1L), any(), any(), any());
    }

    @Test
    void providerFailureFallsBackAndLogsDegraded() {
        AiProvider provider = req -> {
            throw new IllegalStateException("模型不可用");
        };
        when(repository.findDefaultModel()).thenReturn(null);
        when(repository.findActivePrompt(anyString())).thenReturn(null);
        when(fallbackProvider.generate(any())).thenThrow(new IllegalStateException("mock off"));
        when(repository.insertCallLog(anyString(), anyString(), any(), any(), any(), any(), anyInt(),
                anyString(), anyBoolean(), anyInt(), anyInt(), anyInt(), any(), any(), any(), any(), any()))
                .thenReturn(99L);

        AiGatewayService service = new AiGatewayService(provider, fallbackProvider, repository, 1000);
        AiCallResult result = service.call(request("演示模式兜底回复"));

        assertThat(result.degraded()).isTrue();
        assertThat(result.content()).isEqualTo("演示模式兜底回复");
        verify(repository).insertCallLog(eq("consultation"), eq("consultation_chat"), any(), any(),
                any(), any(), anyInt(), eq("degraded"), eq(true), anyInt(), anyInt(), anyInt(),
                eq("consultation"), eq(1L), any(), any(), any());
    }

    @Test
    void timeoutFallsBackWithoutBlockingFlow() {
        AiProvider provider = req -> {
            Thread.sleep(600);
            return "迟到的回复";
        };
        when(repository.findDefaultModel()).thenReturn(new ModelConfigRow(1, "mock", "mock-demo",
                50, new BigDecimal("0.4"), 1200));
        when(repository.findActivePrompt(anyString())).thenReturn(null);
        when(fallbackProvider.generate(any())).thenThrow(new IllegalStateException("mock off"));
        when(repository.insertCallLog(anyString(), anyString(), any(), any(), any(), any(), anyInt(),
                anyString(), anyBoolean(), anyInt(), anyInt(), anyInt(), any(), any(), any(), any(), any()))
                .thenReturn(100L);

        AiGatewayService service = new AiGatewayService(provider, fallbackProvider, repository, 50);
        AiCallResult result = service.call(request("超时兜底"));

        assertThat(result.degraded()).isTrue();
        assertThat(result.content()).isEqualTo("超时兜底");
    }

    @Test
    void blankModelResponseIsTreatedAsDegraded() {
        AiProvider provider = req -> "   ";
        when(repository.findDefaultModel()).thenReturn(null);
        when(repository.findActivePrompt(anyString())).thenReturn(null);
        when(fallbackProvider.generate(any())).thenThrow(new IllegalStateException("mock off"));
        when(repository.insertCallLog(anyString(), anyString(), any(), any(), any(), any(), anyInt(),
                anyString(), anyBoolean(), anyInt(), anyInt(), anyInt(), any(), any(), any(), any(), any()))
                .thenReturn(101L);

        AiGatewayService service = new AiGatewayService(provider, fallbackProvider, repository, 1000);
        AiCallResult result = service.call(request("空回复兜底"));

        assertThat(result.degraded()).isTrue();
        assertThat(result.content()).isEqualTo("空回复兜底");
    }

    @Test
    void promptTemplateIsRenderedBeforeCallingProvider() {
        AiProvider provider = req -> req.userPrompt();
        when(repository.findDefaultModel()).thenReturn(null);
        when(repository.findActivePrompt("consultation_chat")).thenReturn(
                new PromptTemplateRow(5, "system", "患者说：{{input}}，请追问"));
        when(repository.insertCallLog(anyString(), anyString(), any(), any(), any(), any(), anyInt(),
                anyString(), anyBoolean(), anyInt(), anyInt(), anyInt(), any(), any(), any(), any(), any()))
                .thenReturn(102L);

        AiGatewayService service = new AiGatewayService(provider, fallbackProvider, repository, 1000);
        AiCallResult result = service.call(request("兜底"));

        assertThat(result.content()).isEqualTo("患者说：我咳嗽三天了，请追问");
    }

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
}
