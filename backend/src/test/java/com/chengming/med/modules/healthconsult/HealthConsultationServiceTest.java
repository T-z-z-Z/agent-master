package com.chengming.med.modules.healthconsult;

import com.chengming.med.common.audit.AuditService;
import com.chengming.med.common.config.SystemConfigService;
import com.chengming.med.common.error.AppException;
import com.chengming.med.modules.aigateway.AiCallResult;
import com.chengming.med.modules.aigateway.AiGatewayService;
import com.chengming.med.modules.healthconsult.dto.HealthConsultRequest;
import com.chengming.med.modules.healthconsult.dto.HealthConsultView;
import com.chengming.med.modules.knowledge.KnowledgeService;
import com.chengming.med.modules.knowledge.dto.KnowledgeDetail;
import com.chengming.med.modules.knowledge.dto.KnowledgeSummary;
import com.chengming.med.support.TestFixtures;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class HealthConsultationServiceTest {

    @Mock
    private HealthConsultationRepository repository;
    @Mock
    private KnowledgeService knowledgeService;
    @Mock
    private AiGatewayService aiGateway;
    @Mock
    private SystemConfigService configService;
    @Mock
    private AuditService auditService;

    private HealthConsultationService service;

    @BeforeEach
    void setUp() {
        TestFixtures.loginAs(TestFixtures.patient());
        service = new HealthConsultationService(repository, knowledgeService, aiGateway, configService, auditService);
        when(configService.disclaimer()).thenReturn("免责声明");
    }

    @AfterEach
    void tearDown() {
        TestFixtures.logout();
    }

    private HealthConsultView view(String source) {
        return new HealthConsultView(1, "disease", "咳嗽怎么办？", "回答", source,
                "knowledge".equals(source) ? 1L : null, null, LocalDateTime.now(), false, null);
    }

    @Test
    void diseaseQuestionPrefersPublishedKnowledge() {
        when(knowledgeService.search(anyString(), eq(null), eq(1))).thenReturn(List.of(
                new KnowledgeSummary(1, "咳嗽护理", 1, "呼吸系统", "摘要", "published", "来源",
                        LocalDateTime.now(), LocalDateTime.now(), 2.5)));
        when(knowledgeService.getPublished(1)).thenReturn(new KnowledgeDetail(1, "咳嗽护理", 1,
                "呼吸系统", "摘要", "多饮水并观察体温变化。", List.of("咳嗽"), "来源", "published",
                null, 6L, "苏蔓", null, null, LocalDateTime.now(), LocalDateTime.now(), LocalDateTime.now()));
        when(repository.insert(anyLong(), anyString(), anyString(), anyString(), anyString(),
                any(), any(), any())).thenReturn(1L);
        when(repository.find(1)).thenReturn(view("knowledge"));

        var result = service.ask(new HealthConsultRequest("disease", "咳嗽三天怎么办？", null));

        assertThat(result.sourceType()).isEqualTo("knowledge");
        verify(aiGateway, never()).call(any());
    }

    @Test
    void medicationQuestionFallsBackWhenModelDegrades() {
        when(knowledgeService.search(anyString(), eq(null), eq(1))).thenReturn(List.of());
        when(aiGateway.call(any())).thenReturn(new AiCallResult("演示模式兜底", true, "mock-demo", 9L, 5));
        when(repository.insert(anyLong(), anyString(), anyString(), anyString(), anyString(),
                any(), any(), any())).thenReturn(2L);
        when(repository.find(2)).thenReturn(view("fallback"));

        var result = service.ask(new HealthConsultRequest("medication", "退烧药可以一起吃吗？", null));

        assertThat(result.sourceType()).isEqualTo("fallback");
        assertThat(result.degraded()).isTrue();
    }

    @Test
    void reportMustBelongToCurrentPatient() {
        when(repository.findReport(3)).thenReturn(new ReportBrief(3, 11, "血常规", "演示医院", null));

        assertThatThrownBy(() -> service.ask(new HealthConsultRequest("report", "帮我看看这份报告", 3L)))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("不存在");
        verify(aiGateway, never()).call(any());
    }

    @Test
    void invalidTypeIsRejected() {
        assertThatThrownBy(() -> service.ask(new HealthConsultRequest("unknown", "这是一个问题", null)))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("类型");
    }
}
