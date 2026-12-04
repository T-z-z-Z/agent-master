package com.chengming.med.modules.diagnosis;

import com.chengming.med.common.config.SystemConfigService;
import com.chengming.med.common.error.AppException;
import com.chengming.med.modules.aigateway.AiCallResult;
import com.chengming.med.modules.aigateway.AiGatewayService;
import com.chengming.med.modules.consultation.ConsultationRepository;
import com.chengming.med.modules.consultation.ConsultationRow;
import com.chengming.med.modules.knowledge.KnowledgeService;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DiagnosisServiceTest {

    @Mock
    private DiagnosisRepository repository;
    @Mock
    private ConsultationRepository consultationRepository;
    @Mock
    private KnowledgeService knowledgeService;
    @Mock
    private AiGatewayService aiGateway;
    @Mock
    private SystemConfigService configService;

    private DiagnosisService service;

    @BeforeEach
    void setUp() {
        TestFixtures.loginAs(TestFixtures.doctor());
        service = new DiagnosisService(repository, consultationRepository, knowledgeService,
                aiGateway, configService);
        when(configService.disclaimer()).thenReturn("免责声明");
    }

    @AfterEach
    void tearDown() {
        TestFixtures.logout();
    }

    private ConsultationRow row(String status, Long doctorId) {
        return new ConsultationRow(5, "C-20261204-ABC", 10, 1L, 1L, doctorId, status, "low",
                "咳嗽三天", "摘要", "分析", "建议", "门诊", "呼吸系统", null, LocalDateTime.now(),
                null, null, null, 2, LocalDateTime.now(), LocalDateTime.now(),
                "呼吸内科", "呼吸内科", doctorId == null ? null : "周砚", "林知夏");
    }

    @Test
    void diagnosisRequiresAcceptedConsultation() {
        when(consultationRepository.find(5)).thenReturn(row("pending", null));

        assertThatThrownBy(() -> service.diagnose(5))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("先接诊");
    }

    @Test
    void onlyAssignedDoctorCanUseDiagnosis() {
        when(consultationRepository.find(5)).thenReturn(row("processing", 3L));

        assertThatThrownBy(() -> service.diagnose(5))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("本人接诊");
        verify(aiGateway, never()).call(any());
    }

    @Test
    void diagnosisReturnsCasesAndKnowledgeAndPersistsSnapshot() {
        when(consultationRepository.find(5)).thenReturn(row("processing", 2L));
        when(consultationRepository.findSymptom(5)).thenReturn(null);
        when(repository.storedSnapshots(5)).thenReturn(List.of());
        when(repository.searchCases(anyLong(), anyString(), anyInt())).thenReturn(List.of(
                new SimilarCaseRow(1, "CASE-01", 32, "female", "咳嗽", "咳嗽、发热", "上呼吸道感染",
                        new BigDecimal("88.5"), 1)));
        when(aiGateway.call(any())).thenReturn(new AiCallResult("辅助诊断提示", true, "mock-demo", 1L, 5));
        when(knowledgeService.search(anyString(), any(), anyInt())).thenReturn(List.of(
                new KnowledgeSummary(1, "咳嗽护理", 1, "呼吸系统", "摘要", "published", "来源",
                        LocalDateTime.now(), LocalDateTime.now(), 2.0)));

        var view = service.diagnose(5);

        assertThat(view.degraded()).isTrue();
        assertThat(view.similarCases()).hasSize(1);
        assertThat(view.knowledge()).hasSize(1);
        verify(repository).saveSnapshot(5, 1, new BigDecimal("88.5"), 1);
    }

    @Test
    void existingSnapshotsAreReused() {
        when(consultationRepository.find(5)).thenReturn(row("processing", 2L));
        when(repository.storedSnapshots(5)).thenReturn(List.of(
                new SimilarCaseRow(2, "CASE-02", 40, "male", "胸闷", "胸闷、心悸", "心律失常",
                        new BigDecimal("75.0"), 1)));
        when(aiGateway.call(any())).thenReturn(new AiCallResult("提示", false, "mock", 1L, 5));
        when(knowledgeService.search(anyString(), any(), anyInt())).thenReturn(List.of());

        var view = service.diagnose(5);

        assertThat(view.similarCases()).hasSize(1);
        verify(repository, never()).searchCases(anyLong(), anyString(), anyInt());
    }
}
