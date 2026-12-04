package com.chengming.med.service;

import com.chengming.med.domain.auth.AccountRow;
import com.chengming.med.domain.auth.SessionRow;
import com.chengming.med.dto.auth.ChangePasswordRequest;
import com.chengming.med.dto.auth.LoginRequest;
import com.chengming.med.dto.auth.LoginResponse;
import com.chengming.med.dto.auth.RegisterRequest;
import com.chengming.med.exception.AppException;
import com.chengming.med.repository.AuditRepository;
import com.chengming.med.repository.AuthRepository;
import com.chengming.med.support.TestFixtures;
import java.time.LocalDateTime;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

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
class AuthServiceTest {

    @Mock
    private AuthRepository authRepository;
    @Mock
    private AuditRepository auditRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(authRepository, auditRepository, passwordEncoder, 7);
    }

    @AfterEach
    void tearDown() {
        TestFixtures.logout();
    }

    private AccountRow account(String status) {
        return new AccountRow(10, "patient@demo", "$2b$hash", "patient", "林知夏",
                "13800001001", "patient@demo.local", status, null, null);
    }

    @Test
    void loginSuccessCreatesSessionAndReturnsUser() {
        when(authRepository.findByUsername("patient@demo")).thenReturn(account("active"));
        when(passwordEncoder.matches("demo1234", "$2b$hash")).thenReturn(true);
        when(authRepository.newSessionId()).thenReturn("session-1");
        when(authRepository.permissions(10)).thenReturn(Set.of("consultation.use"));

        LoginResponse response = service.login(new LoginRequest("patient@demo", "demo1234"));

        assertThat(response.token()).isNotBlank();
        assertThat(response.expiresAt()).isAfter(LocalDateTime.now());
        assertThat(response.user().roleType()).isEqualTo("patient");
        assertThat(response.user().permissions()).contains("consultation.use");
        verify(authRepository).createSession(eq("session-1"), eq(10L), anyString(), any(), any(), any(), any());
        verify(authRepository).updateLastLogin(10);
    }

    @Test
    void loginRejectsWrongPasswordAndDisabledAccount() {
        when(authRepository.findByUsername("patient@demo")).thenReturn(account("active"));
        when(passwordEncoder.matches("bad", "$2b$hash")).thenReturn(false);

        assertThatThrownBy(() -> service.login(new LoginRequest("patient@demo", "bad")))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("账号或密码");

        when(authRepository.findByUsername("patient@demo")).thenReturn(account("disabled"));
        when(passwordEncoder.matches("demo1234", "$2b$hash")).thenReturn(true);
        assertThatThrownBy(() -> service.login(new LoginRequest("patient@demo", "demo1234")))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("禁用");
        verify(authRepository, never()).createSession(anyString(), anyLong(), anyString(), any(), any(), any(), any());
    }

    @Test
    void registerRejectsDuplicateUsername() {
        when(authRepository.usernameExists("patient@demo")).thenReturn(true);

        assertThatThrownBy(() -> service.register(
                new RegisterRequest("patient@demo", "demo1234", "林知夏", "", "")))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("已被注册");
        verify(authRepository, never()).createPatient(anyString(), anyString(), anyString(), any(), any());
    }

    @Test
    void registerCreatesPatientWithHashedPassword() {
        when(authRepository.usernameExists("new@demo")).thenReturn(false);
        when(authRepository.phoneExists("13800001111")).thenReturn(false);
        when(passwordEncoder.encode("demo1234")).thenReturn("$encoded");
        when(authRepository.createPatient("new@demo", "$encoded", "新用户", "13800001111", null))
                .thenReturn(20L);
        when(authRepository.findById(20L)).thenReturn(new AccountRow(20, "new@demo", "$encoded",
                "patient", "新用户", "13800001111", null, "active", null, null));

        var view = service.register(new RegisterRequest("new@demo", "demo1234", "新用户", "13800001111", ""));

        assertThat(view.id()).isEqualTo(20);
        assertThat(view.roleType()).isEqualTo("patient");
        verify(authRepository).createPatient("new@demo", "$encoded", "新用户", "13800001111", null);
    }

    @Test
    void passwordStrengthRejectsWeakPasswords() {
        assertThatThrownBy(() -> service.validatePassword("12345678"))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("字母和数字");
        assertThatThrownBy(() -> service.validatePassword("abc"))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("8-64");
    }

    @Test
    void authenticateRejectsExpiredAndRevokedSessions() {
        SessionRow expired = new SessionRow("s1", 10, LocalDateTime.now().minusMinutes(1), null,
                account("active"));
        when(authRepository.findSession(anyString())).thenReturn(expired);
        assertThatThrownBy(() -> service.authenticate("token"))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("过期");

        SessionRow revoked = new SessionRow("s1", 10, LocalDateTime.now().plusDays(1), LocalDateTime.now(),
                account("active"));
        when(authRepository.findSession(anyString())).thenReturn(revoked);
        assertThatThrownBy(() -> service.authenticate("token"))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("失效");
    }

    @Test
    void changePasswordRevokesAllSessions() {
        TestFixtures.loginAs(TestFixtures.patient());
        when(authRepository.findById(10)).thenReturn(account("active"));
        when(passwordEncoder.matches("old12345", "$2b$hash")).thenReturn(true);
        when(passwordEncoder.matches("new12345", "$2b$hash")).thenReturn(false);
        when(passwordEncoder.encode("new12345")).thenReturn("$new");

        service.changePassword(new ChangePasswordRequest("old12345", "new12345"));

        verify(authRepository).updatePassword(10, "$new");
        verify(authRepository).revokeAllSessions(10, "password_changed");
    }

    @Test
    void changePasswordRejectsWrongOldPassword() {
        TestFixtures.loginAs(TestFixtures.patient());
        when(authRepository.findById(10)).thenReturn(account("active"));
        when(passwordEncoder.matches("bad", "$2b$hash")).thenReturn(false);

        assertThatThrownBy(() -> service.changePassword(new ChangePasswordRequest("bad", "new12345")))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("原密码");
    }
}
