package com.chengming.med.modules.doctorsettings;

import com.chengming.med.common.audit.AuditService;
import com.chengming.med.common.error.AppException;
import com.chengming.med.modules.doctorsettings.dto.DoctorProfileView;
import com.chengming.med.modules.doctorsettings.dto.UpdateDoctorProfileRequest;
import com.chengming.med.modules.doctorsettings.dto.WorkStatusRequest;
import com.chengming.med.support.TestFixtures;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DoctorSettingsServiceTest {

    @Mock
    private DoctorSettingsRepository repository;
    @Mock
    private AuditService auditService;

    private DoctorSettingsService service;

    @BeforeEach
    void setUp() {
        TestFixtures.loginAs(TestFixtures.doctor());
        service = new DoctorSettingsService(repository, auditService);
    }

    @AfterEach
    void tearDown() {
        TestFixtures.logout();
    }

    private DoctorProfileView profile() {
        return new DoctorProfileView(2, "doctor@demo", "周砚", "副主任医师", "简介",
                1L, "呼吸内科", "online", "13800000002", "doctor@demo.local");
    }

    @Test
    void patientCannotAccessDoctorSettings() {
        TestFixtures.loginAs(TestFixtures.patient());

        assertThatThrownBy(service::profile)
                .isInstanceOf(AppException.class)
                .hasMessageContaining("仅医生");
    }

    @Test
    void invalidWorkStatusIsRejected() {
        assertThatThrownBy(() -> service.updateWorkStatus(new WorkStatusRequest("busy")))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("工作状态");
    }

    @Test
    void workStatusUpdateIsPersisted() {
        when(repository.find(2)).thenReturn(profile());

        var view = service.updateWorkStatus(new WorkStatusRequest("offline"));

        assertThat(view.workStatus()).isEqualTo("online");
        verify(repository).updateWorkStatus(2, "offline");
    }

    @Test
    void duplicatePhoneIsRejected() {
        when(repository.phoneUsedByOther("13800000002", 2)).thenReturn(true);

        assertThatThrownBy(() -> service.updateProfile(new UpdateDoctorProfileRequest(
                "周砚", "副主任医师", "简介", "13800000002", null)))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("其他账号");
        verify(repository, org.mockito.Mockito.never()).updateProfile(anyLong(),
                org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any());
    }
}
