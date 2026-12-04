package com.chengming.med.modules.workbench;

import com.chengming.med.common.audit.AuditService;
import com.chengming.med.common.error.AppException;
import com.chengming.med.modules.consultation.ConsultationRepository;
import com.chengming.med.modules.consultation.ConsultationRow;
import com.chengming.med.modules.consultation.ConsultationService;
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
class WorkbenchServiceTest {

    @Mock
    private WorkbenchRepository repository;
    @Mock
    private ConsultationRepository consultationRepository;
    @Mock
    private ConsultationService consultationService;
    @Mock
    private NotificationService notificationService;
    @Mock
    private AuditService auditService;

    private WorkbenchService service;

    @BeforeEach
    void setUp() {
        TestFixtures.loginAs(TestFixtures.doctor());
        service = new WorkbenchService(repository, consultationRepository, consultationService,
                notificationService, auditService);
    }

    @AfterEach
    void tearDown() {
        TestFixtures.logout();
    }

    private ConsultationRow pending(long departmentId) {
        return new ConsultationRow(5, "C-20261204-ABC", 10, departmentId, 1L, null, "pending", "low",
                "咳嗽三天", "摘要", "分析", "建议", "门诊", "呼吸系统", null, LocalDateTime.now(),
                null, null, null, 2, LocalDateTime.now(), LocalDateTime.now(),
                "呼吸内科", "呼吸内科", null, "林知夏");
    }

    @Test
    void patientCannotAccessWorkbench() {
        TestFixtures.loginAs(TestFixtures.patient());

        assertThatThrownBy(service::stats)
                .isInstanceOf(AppException.class)
                .hasMessageContaining("仅医生");
    }

    @Test
    void offlineDoctorCannotAccept() {
        when(repository.isOnline(2)).thenReturn(false);

        assertThatThrownBy(() -> service.accept(5))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("离线");
        verify(repository, never()).accept(anyLong(), anyLong(), anyLong());
    }

    @Test
    void acceptLocksConsultationAndNotifiesPatient() {
        when(repository.isOnline(2)).thenReturn(true);
        when(consultationRepository.find(5)).thenReturn(pending(1));
        when(repository.accept(5, 2, 1)).thenReturn(1);
        when(consultationService.getForDoctor(eq(5L), any())).thenReturn(null);

        service.accept(5);

        verify(repository).accept(5, 2, 1);
        verify(consultationRepository).insertStatusLog(eq(5L), eq("pending"), eq("processing"),
                eq(2L), eq("周砚"), anyString());
        verify(notificationService).notifyUser(eq(10L), eq("system"), anyString(), anyString(),
                eq("consultation"), eq(5L));
    }

    @Test
    void concurrentAcceptIsRejected() {
        when(repository.isOnline(2)).thenReturn(true);
        when(consultationRepository.find(5)).thenReturn(pending(1));
        when(repository.accept(5, 2, 1)).thenReturn(0);

        assertThatThrownBy(() -> service.accept(5))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("其他医生");
        verify(notificationService, never()).notifyUser(anyLong(), anyString(), anyString(),
                anyString(), anyString(), anyLong());
    }

    @Test
    void cannotAcceptConsultationFromOtherDepartment() {
        when(repository.isOnline(2)).thenReturn(true);
        when(consultationRepository.find(5)).thenReturn(pending(2));

        assertThatThrownBy(() -> service.accept(5))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("本科室");
        verify(repository, never()).accept(anyLong(), anyLong(), anyLong());
    }
}
