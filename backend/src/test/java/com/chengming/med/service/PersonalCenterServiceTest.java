package com.chengming.med.service;

import com.chengming.med.domain.personal.FavoriteTarget;
import com.chengming.med.dto.personal.CancelAccountRequest;
import com.chengming.med.dto.personal.FavoriteRequest;
import com.chengming.med.exception.AppException;
import com.chengming.med.repository.PersonalCenterRepository;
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
class PersonalCenterServiceTest {

    @Mock
    private PersonalCenterRepository repository;
    @Mock
    private NotificationService notificationService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuditService auditService;

    private PersonalCenterService service;

    @BeforeEach
    void setUp() {
        TestFixtures.loginAs(TestFixtures.patient());
        service = new PersonalCenterService(repository, notificationService, passwordEncoder, auditService);
    }

    @AfterEach
    void tearDown() {
        TestFixtures.logout();
    }

    @Test
    void cannotFavoriteOfflineKnowledge() {
        when(repository.favoriteTarget(10, "knowledge", 4)).thenReturn(
                new FavoriteTarget("护理指南", "摘要", "offline", false));

        assertThatThrownBy(() -> service.addFavorite(new FavoriteRequest("knowledge", 4L)))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("不可收藏");
        verify(repository, never()).insertFavorite(anyLong(), anyString(), anyLong());
    }

    @Test
    void cannotCancelAccountWithBlockingConsultation() {
        when(repository.passwordHash(10)).thenReturn("$hash");
        when(passwordEncoder.matches("demo1234", "$hash")).thenReturn(true);
        when(repository.countBlockingConsultations(10)).thenReturn(1L);

        assertThatThrownBy(() -> service.cancelAccount(new CancelAccountRequest("demo1234", "注销账号")))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("待处理");
        verify(repository, never()).anonymizeAndDisable(anyLong());
    }

    @Test
    void cancelAccountAnonymizesAndRevokesSessions() {
        when(repository.passwordHash(10)).thenReturn("$hash");
        when(passwordEncoder.matches("demo1234", "$hash")).thenReturn(true);
        when(repository.countBlockingConsultations(10)).thenReturn(0L);

        service.cancelAccount(new CancelAccountRequest("demo1234", "注销账号"));

        verify(repository).anonymizeAndDisable(10);
        verify(repository).revokeSessions(10);
        verify(auditService).record(eq("account.cancel"), eq("sys_user"), eq(10L), any(), any());
    }

    @Test
    void cancelAccountRequiresCorrectPassword() {
        when(repository.passwordHash(10)).thenReturn("$hash");
        when(passwordEncoder.matches("bad", "$hash")).thenReturn(false);

        assertThatThrownBy(() -> service.cancelAccount(new CancelAccountRequest("bad", "注销账号")))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("密码不正确");
    }
}
