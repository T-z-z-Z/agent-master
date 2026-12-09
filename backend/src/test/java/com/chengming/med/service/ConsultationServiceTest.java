package com.chengming.med.service;

import com.chengming.med.domain.consultation.ConsultationRow;
import com.chengming.med.domain.consultation.DepartmentRow;
import com.chengming.med.domain.consultation.MessageRow;
import com.chengming.med.domain.consultation.PatientHealthBasics;
import com.chengming.med.domain.consultation.RedFlagDetector;
import com.chengming.med.domain.consultation.SymptomRow;
import com.chengming.med.dto.ai.AiCallResult;
import com.chengming.med.dto.consultation.AnalysisView;
import com.chengming.med.dto.consultation.CreateConsultationRequest;
import com.chengming.med.dto.consultation.SubmitConsultationRequest;
import com.chengming.med.exception.AppException;
import com.chengming.med.repository.ConsultationRepository;
import com.chengming.med.support.TestFixtures;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;


@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ConsultationServiceTest {

    @Mock
    private ConsultationRepository repository;
    @Mock
    private AiGatewayService aiGateway;
    @Mock
    private SystemConfigService configService;
    @Mock
    private AuditService auditService;

    private ConsultationService service;

    @BeforeEach
    void setUp() {
        TestFixtures.loginAs(TestFixtures.patient());
        service = new ConsultationService(repository, aiGateway, configService,
                new RedFlagDetector(), auditService);
        when(configService.getInt("consultation.daily_limit", 20)).thenReturn(20);
        when(configService.getInt("consultation.max_rounds", 10)).thenReturn(10);
        when(configService.disclaimer()).thenReturn("免责声明");
    }

    @AfterEach
    void tearDown() {
        TestFixtures.logout();
    }

    private ConsultationRow row(String status, String risk, String aiAnalysis, Long suggestedDept,
                                Long doctorId, Long departmentId, int version) {
        return new ConsultationRow(5, "C-20261204-ABC123", 10, departmentId, suggestedDept, doctorId,
                status, risk, "咳嗽三天", "主诉：咳嗽", aiAnalysis, "建议观察", "2-3 天内门诊",
                "呼吸系统", null, null, null, null, null, version,
                LocalDateTime.now(), LocalDateTime.now(), "呼吸内科", "呼吸内科", "周砚", "林知夏");
    }

    private SymptomRow symptom(boolean duration, boolean accompanying, boolean past) {
        return new SymptomRow(5, "咳嗽三天", duration ? "3天" : null, "moderate", new BigDecimal("37.2"),
                accompanying ? "咳嗽、咽痛" : null, past ? "无特殊" : null, "无", "无",
                "呼吸系统", duration, accompanying, past);
    }

    @Test
    void createRejectsWhenDailyLimitReached() {
        when(repository.countTodayByPatient(10)).thenReturn(20L);

        assertThatThrownBy(() -> service.create(new CreateConsultationRequest("咳嗽三天")))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("上限");
        verify(repository, never()).insertConsultation(anyString(), anyLong(), anyString());
    }

    @Test
    void createBuildsDraftWithGreetingAndStatusLog() {
        when(repository.countTodayByPatient(10)).thenReturn(0L);
        when(repository.findPatientHealthBasics(10)).thenReturn(new PatientHealthBasics("无", "青霉素过敏"));
        when(repository.insertConsultation(anyString(), eq(10L), eq("咳嗽三天"))).thenReturn(5L);
        when(repository.find(5)).thenReturn(row("draft", "low", null, null, null, null, 1));
        when(repository.findSymptom(5)).thenReturn(symptom(true, true, true));
        when(repository.listMessages(5)).thenReturn(List.of());
        when(repository.countMessagesBySender(5, "patient")).thenReturn(0);

        var detail = service.create(new CreateConsultationRequest("咳嗽三天"));

        assertThat(detail.consultation().status()).isEqualTo("draft");
        verify(repository).insertSymptom(eq(5L), eq("咳嗽三天"), eq("无"), eq("青霉素过敏"));
        verify(repository).insertMessage(eq(5L), eq("ai"), eq(null), eq("text"), anyString(), eq(1));
        verify(repository).insertStatusLog(eq(5L), eq(null), eq("draft"), eq(10L), eq("林知夏"), anyString());
    }

    @Test
    void messageAfterSubmitIsRejected() {
        when(repository.find(5)).thenReturn(row("pending", "low", "分析", 1L, null, 1L, 2));

        assertThatThrownBy(() -> service.sendMessage(5, "补充一句"))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("不能继续对话");
        verify(repository, never()).insertMessage(anyLong(), anyString(), any(), anyString(), anyString(), anyInt());
    }

    @Test
    void redFlagMessageInterruptsNormalFollowUp() {
        ConsultationRow active = row("in_progress", "low", null, null, null, 1L, 2);
        when(repository.find(5)).thenReturn(active);
        when(repository.countMessagesBySender(5, "patient")).thenReturn(0, 1);
        when(repository.nextSequence(5)).thenReturn(2, 3);
        when(repository.findSymptom(5)).thenReturn(symptom(false, false, false));
        when(repository.listMessages(5)).thenReturn(List.of(
                new MessageRow(1, "patient", 10L, "text", "我突然胸痛而且呼吸困难", 2, LocalDateTime.now())));
        when(repository.find(5)).thenReturn(row("in_progress", "high", null, null, null, 1L, 3));

        var response = service.sendMessage(5, "我突然胸痛而且呼吸困难");

        assertThat(response.degraded()).isFalse();
        verify(repository).updateRisk(eq(5L), eq("high"), eq("立即就医"));
        verify(repository).insertMessage(eq(5L), eq("ai"), eq(null), eq("text"),
                org.mockito.ArgumentMatchers.contains("120"), anyInt());
        verify(aiGateway, never()).call(any());
    }

    @Test
    void analysisRequiresThreeRoundsAndTwoSlots() {
        when(repository.find(5)).thenReturn(row("in_progress", "low", null, null, null, 1L, 2));
        when(repository.findSymptom(5)).thenReturn(symptom(true, false, false));
        when(repository.countMessagesBySender(5, "patient")).thenReturn(2);
        when(repository.listMessages(5)).thenReturn(List.of(
                new MessageRow(1, "patient", 10L, "text", "咳嗽三天", 1, LocalDateTime.now())));

        assertThatThrownBy(() -> service.analyze(5))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("至少完成 3 轮");
        verify(aiGateway, never()).call(any());
    }

    @Test
    void analysisPersistsStructuredResultAndDepartment() {
        when(repository.find(5)).thenReturn(row("in_progress", "low", null, null, null, 1L, 2));
        when(repository.findSymptom(5)).thenReturn(symptom(true, true, false));
        when(repository.countMessagesBySender(5, "patient")).thenReturn(3);
        when(repository.listMessages(5)).thenReturn(List.of(
                new MessageRow(1, "patient", 10L, "text", "咳嗽三天，有咽痛", 1, LocalDateTime.now())));
        when(aiGateway.call(any())).thenReturn(new AiCallResult("""
                {"summary":"咳嗽三天","analysis":"考虑呼吸道感染可能","advice":"多饮水",
                 "suggestedDepartmentCode":"respiratory","urgency":"2-3 天内门诊","riskLevel":"low",
                 "symptomCategory":"呼吸系统","careAdvice":["休息"],"visitSignals":["气促"]}
                """, false, "mock-demo", 77L, 10));
        when(repository.findDepartmentByCode("respiratory"))
                .thenReturn(new DepartmentRow(1, "respiratory", "呼吸内科"));

        AnalysisView view = service.analyze(5);

        assertThat(view.suggestedDepartmentId()).isEqualTo(1L);
        assertThat(view.riskLevel()).isEqualTo("low");
        assertThat(view.careAdvice()).contains("休息");
        verify(repository).updateAnalysis(eq(5L), eq("咳嗽三天"), eq("考虑呼吸道感染可能"),
                eq("多饮水"), eq("2-3 天内门诊"), eq("low"), eq("呼吸系统"), eq(1L), anyString());
    }

    @Test
    void submitRequiresAnalysisBeforeReview() {
        when(repository.find(5)).thenReturn(row("in_progress", "low", null, 1L, null, 1L, 2));
        when(repository.findSymptom(5)).thenReturn(symptom(true, true, false));
        when(repository.countMessagesBySender(5, "patient")).thenReturn(3);
        when(repository.listMessages(5)).thenReturn(List.of(
                new MessageRow(1, "patient", 10L, "text", "咳嗽三天，有咽痛", 1, LocalDateTime.now())));

        assertThatThrownBy(() -> service.submit(5, new SubmitConsultationRequest(1L)))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("先生成症状分析");
    }

    @Test
    void submitMovesConsultationToPendingDepartmentPool() {
        when(repository.find(5)).thenReturn(row("in_progress", "low", "分析", 1L, null, null, 2));
        when(repository.findSymptom(5)).thenReturn(symptom(true, true, false));
        when(repository.countMessagesBySender(5, "patient")).thenReturn(3);
        when(repository.listMessages(5)).thenReturn(List.of(
                new MessageRow(1, "patient", 10L, "text", "咳嗽三天，有咽痛", 1, LocalDateTime.now())));
        when(repository.findActiveDepartment(1L)).thenReturn(new DepartmentRow(1, "respiratory", "呼吸内科"));
        when(repository.markSubmitted(5, 2, 1)).thenReturn(1);

        service.submit(5, new SubmitConsultationRequest(1L));

        verify(repository).markSubmitted(5, 2, 1);
        verify(repository).insertStatusLog(eq(5L), eq("in_progress"), eq("pending"),
                eq(10L), eq("林知夏"), anyString());
    }

    @Test
    void withdrawOnlyWorksForPendingConsultation() {
        when(repository.find(5)).thenReturn(row("in_progress", "low", "分析", 1L, null, 1L, 2));
        when(repository.markClosed(5, "患者撤回")).thenReturn(0);

        assertThatThrownBy(() -> service.withdraw(5))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("只有待处理");
    }

    @Test
    void doctorFromOtherDepartmentCannotViewPendingConsultation() {
        when(repository.find(5)).thenReturn(row("pending", "low", "分析", 1L, null, 1L, 2));

        assertThatThrownBy(() -> service.getForDoctor(5, TestFixtures.doctor(3, 2L)))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("本科室");
    }

    @Test
    void assignedDoctorCanViewFullConversation() {
        when(repository.find(5)).thenReturn(row("processing", "low", "分析", 1L, 2L, 1L, 3));
        when(repository.findSymptom(5)).thenReturn(symptom(true, true, true));
        when(repository.countMessagesBySender(5, "patient")).thenReturn(3);
        when(repository.listMessages(5)).thenReturn(List.of(
                new MessageRow(1, "patient", 10L, "text", "咳嗽三天", 1, LocalDateTime.now())));

        var detail = service.getForDoctor(5, TestFixtures.doctor(2, 1L));

        assertThat(detail.messages()).hasSize(1);
    }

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
}
