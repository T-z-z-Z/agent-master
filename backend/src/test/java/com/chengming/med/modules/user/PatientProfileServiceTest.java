package com.chengming.med.modules.user;

import com.chengming.med.common.audit.AuditService;
import com.chengming.med.common.error.AppException;
import com.chengming.med.modules.user.dto.PatientProfileView;
import com.chengming.med.modules.user.dto.UpdatePatientProfileRequest;
import com.chengming.med.support.TestFixtures;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PatientProfileServiceTest {

    @Mock
    private PatientProfileRepository repository;
    @Mock
    private AuditService auditService;

    @AfterEach
    void tearDown() {
        TestFixtures.logout();
    }

    @Test
    void doctorCannotReadPatientProfile() {
        TestFixtures.loginAs(TestFixtures.doctor());
        PatientProfileService service = new PatientProfileService(repository, auditService);

        assertThatThrownBy(service::getMyProfile)
                .isInstanceOf(AppException.class)
                .hasMessageContaining("仅患者");
    }

    @Test
    void updateRejectsInvalidPhoneAndDuplicatePhone() {
        TestFixtures.loginAs(TestFixtures.patient());
        PatientProfileService service = new PatientProfileService(repository, auditService);

        assertThatThrownBy(() -> service.updateMyProfile(new UpdatePatientProfileRequest(
                "知夏", "female", LocalDate.of(1995, 5, 1), new BigDecimal("165"),
                new BigDecimal("52"), null, null, "123", null)))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("手机号");

        when(repository.phoneUsedByOther("13800001001", 10)).thenReturn(true);
        assertThatThrownBy(() -> service.updateMyProfile(new UpdatePatientProfileRequest(
                "知夏", "female", LocalDate.of(1995, 5, 1), new BigDecimal("165"),
                new BigDecimal("52"), null, null, "13800001001", null)))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("其他账号");
        verify(repository, never()).updateProfile(anyLong(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void updatePersistsAndReturnsLatestProfile() {
        TestFixtures.loginAs(TestFixtures.patient());
        PatientProfileView before = new PatientProfileView(10, "patient@demo", "林知夏", "知夏",
                "female", LocalDate.of(1995, 5, 1), 30, new BigDecimal("165"), new BigDecimal("52"),
                null, null, "13800001001", null);
        PatientProfileView after = new PatientProfileView(10, "patient@demo", "林知夏", "林知夏",
                "female", LocalDate.of(1995, 5, 1), 30, new BigDecimal("166"), new BigDecimal("53"),
                "青霉素过敏", "无", "13800001002", "demo@local.test");
        when(repository.find(10)).thenReturn(before, after);

        PatientProfileService service = new PatientProfileService(repository, auditService);
        PatientProfileView result = service.updateMyProfile(new UpdatePatientProfileRequest(
                "林知夏", "female", LocalDate.of(1995, 5, 1), new BigDecimal("166"),
                new BigDecimal("53"), "青霉素过敏", "无", "13800001002", "demo@local.test"));

        assertThat(result.heightCm()).isEqualByComparingTo("166");
        verify(repository).updateProfile(10, "林知夏", "female", LocalDate.of(1995, 5, 1),
                new BigDecimal("166"), new BigDecimal("53"), "青霉素过敏", "无");
        verify(repository).updateContact(10, "林知夏", "13800001002", "demo@local.test");
        verify(auditService).record(any(), any(), any(), any(), any());
    }
}
