package com.chengming.med.modules.medicalrecord;

import com.chengming.med.common.audit.AuditService;
import com.chengming.med.common.config.SystemConfigService;
import com.chengming.med.common.error.AppException;
import com.chengming.med.modules.aigateway.AiCallResult;
import com.chengming.med.modules.aigateway.AiGatewayService;
import com.chengming.med.modules.consultation.ConsultationRepository;
import com.chengming.med.modules.consultation.ConsultationRow;
import com.chengming.med.modules.medicalrecord.dto.MedicalRecordRequest;
import com.chengming.med.modules.personal.NotificationService;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MedicalRecordServiceTest {

    @Mock
    private MedicalRecordRepository repository;
    @Mock
    private ConsultationRepository consultationRepository;
    @Mock
    private AiGatewayService aiGateway;
    @Mock
    private NotificationService notificationService;
    @Mock
    private SystemConfigService configService;
    @Mock
    private AuditService auditService;

    private MedicalRecordService service;

    @BeforeEach
    void setUp() {
        TestFixtures.loginAs(TestFixtures.doctor());
        service = new MedicalRecordService(repository, consultationRepository, aiGateway,
                notificationService, configService, auditService);
    }

    @AfterEach
    void tearDown() {
        TestFixtures.logout();
    }

    private ConsultationRow consultation(String status) {
        return new ConsultationRow(5, "C-20261204-ABC", 10, 1L, 1L, 2L, status, "low",
                "咳嗽三天", "主诉：咳嗽三天", "分析", "建议多饮水", "门诊", "呼吸系统", null,
                LocalDateTime.now(), null, null, null, 2, LocalDateTime.now(), LocalDateTime.now(),
                "呼吸内科", "呼吸内科", "周砚", "林知夏");
    }

    private MedicalRecordRow record(String status, int version) {
        return new MedicalRecordRow(10, 5, 10, 2, "咳嗽三天", "咳嗽三天，伴咽痛。", "考虑上呼吸道感染",
                "多饮水，观察体温", status, LocalDateTime.now(), version,
                LocalDateTime.now(), LocalDateTime.now(), "周砚", "呼吸内科");
    }

    private MedicalRecordRequest request(String action, Integer version) {
        return new MedicalRecordRequest("咳嗽三天", "咳嗽三天，伴咽痛，无发热。", "考虑上呼吸道感染",
                "多饮水，观察体温变化。", action, version);
    }

    @Test
    void publishCreatesRecordCompletesConsultationAndNotifiesPatient() {
        when(consultationRepository.find(5)).thenReturn(consultation("processing"));
        when(repository.findByConsultation(5)).thenReturn(null, record("published", 1));
        when(repository.insert(anyLong(), anyLong(), anyLong(), anyString(), anyString(), anyString(),
                anyString(), eq("published"), anyLong())).thenReturn(10L);
        when(consultationRepository.markCompleted(5, 2)).thenReturn(1);

        var view = service.save(5, request("publish", null));

        assertThat(view.status()).isEqualTo("published");
        verify(repository).insert(eq(5L), eq(10L), eq(2L), eq("咳嗽三天"),
                eq("咳嗽三天，伴咽痛，无发热。"), eq("考虑上呼吸道感染"),
                eq("多饮水，观察体温变化。"), eq("published"), eq(2L));
        verify(consultationRepository).markCompleted(5, 2);
        verify(notificationService).notifyUser(eq(10L), eq("doctor_reply"), anyString(), anyString(),
                eq("consultation"), eq(5L));
    }

    @Test
    void publishedRecordCannotBeEditedAgain() {
        when(consultationRepository.find(5)).thenReturn(consultation("processing"));
        when(repository.findByConsultation(5)).thenReturn(record("published", 1));

        assertThatThrownBy(() -> service.save(5, request("save", 1)))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("已发布");
        verify(repository, never()).update(anyLong(), anyInt(), anyString(), anyString(),
                anyString(), anyString(), anyString(), any());
    }

    @Test
    void staleVersionIsRejected() {
        when(consultationRepository.find(5)).thenReturn(consultation("processing"));
        when(repository.findByConsultation(5)).thenReturn(record("draft", 3));

        assertThatThrownBy(() -> service.save(5, request("save", 2)))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("已被修改");
    }

    @Test
    void shortPresentIllnessIsRejected() {
        when(consultationRepository.find(5)).thenReturn(consultation("processing"));

        assertThatThrownBy(() -> service.save(5,
                new MedicalRecordRequest("咳嗽", "短", "诊断", "医嘱内容", "save", null)))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("现病史");
    }

    @Test
    void draftUsesModelStructuredOutput() {
        when(consultationRepository.find(5)).thenReturn(consultation("processing"));
        when(consultationRepository.findSymptom(5)).thenReturn(null);
        when(aiGateway.call(any())).thenReturn(new AiCallResult("""
                {"chiefComplaint":"咳嗽三天","presentIllness":"咳嗽三天，伴咽痛。",
                 "diagnosisOpinion":"考虑上呼吸道感染","medicalAdvice":"多饮水"}
                """, false, "mock", 1L, 5));

        var draft = service.draft(5);

        assertThat(draft.chiefComplaint()).isEqualTo("咳嗽三天");
        assertThat(draft.diagnosisOpinion()).contains("上呼吸道感染");
        assertThat(draft.degraded()).isFalse();
    }

    @Test
    void doctorCannotEditAnotherDoctorsRecord() {
        ConsultationRow row = consultation("processing");
        row = new ConsultationRow(row.id(), row.consultationNo(), row.patientId(), row.departmentId(),
                row.suggestedDepartmentId(), 3L, row.status(), row.riskLevel(), row.chiefComplaint(),
                row.symptomSummary(), row.aiAnalysis(), row.aiAdvice(), row.urgency(),
                row.symptomCategory(), row.closeReason(), row.submittedAt(), row.acceptedAt(),
                row.completedAt(), row.closedAt(), row.version(), row.createdAt(), row.updatedAt(),
                row.departmentName(), row.suggestedDepartmentName(), row.doctorName(), row.patientName());
        when(consultationRepository.find(5)).thenReturn(row);

        assertThatThrownBy(() -> service.save(5, request("save", null)))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("本人接诊");
    }
}
