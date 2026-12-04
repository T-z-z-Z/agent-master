package com.chengming.med.modules.usermanagement;

import com.chengming.med.common.audit.AuditService;
import com.chengming.med.common.error.AppException;
import com.chengming.med.modules.auth.AuthService;
import com.chengming.med.modules.usermanagement.dto.AdminUserView;
import com.chengming.med.modules.usermanagement.dto.CreateStaffRequest;
import com.chengming.med.modules.usermanagement.dto.UpdateUserStatusRequest;
import com.chengming.med.support.TestFixtures;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;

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
class AdminUserServiceTest {

    @Mock
    private AdminUserRepository repository;
    @Mock
    private AuthService authService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuditService auditService;

    private AdminUserService service;

    @BeforeEach
    void setUp() {
        TestFixtures.loginAs(TestFixtures.admin());
        service = new AdminUserService(repository, authService, passwordEncoder, auditService);
    }

    @AfterEach
    void tearDown() {
        TestFixtures.logout();
    }

    private AdminUserView user(long id, String role, String status, Long departmentId) {
        return new AdminUserView(id, "u" + id, "用户" + id, role, status, null, null,
                departmentId, departmentId == null ? null : "呼吸内科", "医师", "online",
                LocalDateTime.now(), LocalDateTime.now(), 0, 0);
    }

    @Test
    void doctorMustBindDepartment() {
        when(repository.usernameExists("newdoc@demo")).thenReturn(false);
        when(repository.phoneExists(anyString())).thenReturn(false);

        assertThatThrownBy(() -> service.createStaff(new CreateStaffRequest(
                "doctor", "newdoc@demo", "demo1234", "新医生", null, "住院医师", null, "", "")))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("绑定有效科室");
        verify(repository, never()).createStaff(anyString(), anyString(), anyString(), anyString(),
                any(), any());
    }

    @Test
    void duplicateUsernameIsRejected() {
        when(repository.usernameExists("doctor@demo")).thenReturn(true);

        assertThatThrownBy(() -> service.createStaff(new CreateStaffRequest(
                "doctor", "doctor@demo", "demo1234", "新医生", 1L, "住院医师", null, "", "")))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("已存在");
    }

    @Test
    void adminCannotDisableSelf() {
        when(repository.find(1)).thenReturn(user(1, "admin", "active", null));

        assertThatThrownBy(() -> service.updateStatus(1, new UpdateUserStatusRequest("disabled")))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("自己");
    }

    @Test
    void disablingPatientClosesActiveConsultations() {
        when(repository.find(10)).thenReturn(user(10, "patient", "active", null));

        service.updateStatus(10, new UpdateUserStatusRequest("disabled"));

        verify(repository).updateStatus(10, "disabled");
        verify(repository).revokeSessions(10, "disabled");
        verify(repository).closeActiveConsultations(10, "患者账号被禁用，问诊自动关闭");
    }

    @Test
    void doctorWithProcessingConsultationCannotBeDisabled() {
        when(repository.find(2)).thenReturn(user(2, "doctor", "active", 1L));
        when(repository.countProcessingByDoctor(2)).thenReturn(1L);

        assertThatThrownBy(() -> service.updateStatus(2, new UpdateUserStatusRequest("disabled")))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("处理中");
    }

    @Test
    void resetPasswordReturnsTemporaryPasswordAndRevokesSessions() {
        when(repository.find(2)).thenReturn(user(2, "doctor", "active", 1L));
        when(passwordEncoder.encode(anyString())).thenReturn("$temp");

        var result = service.resetPassword(2);

        assertThat(result.temporaryPassword()).hasSize(10).startsWith("Tm");
        verify(repository).updatePassword(eq(2L), eq("$temp"));
        verify(repository).revokeSessions(2, "password_reset");
    }
}
