package com.chengming.med.modules.systemsettings;

import com.chengming.med.common.audit.AuditService;
import com.chengming.med.common.config.ConfigItem;
import com.chengming.med.common.config.SystemConfigService;
import com.chengming.med.common.error.AppException;
import com.chengming.med.modules.systemsettings.dto.ConfigUpdateRequest;
import com.chengming.med.modules.systemsettings.dto.RolePermissionView;
import com.chengming.med.modules.systemsettings.dto.UpdateModelConfigRequest;
import com.chengming.med.modules.systemsettings.dto.UpdateRolePermissionsRequest;
import com.chengming.med.support.TestFixtures;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SystemSettingsServiceTest {

    @Mock
    private SystemSettingsRepository repository;
    @Mock
    private SystemConfigService configService;
    @Mock
    private AuditService auditService;

    private SystemSettingsService service;

    @BeforeEach
    void setUp() {
        TestFixtures.loginAs(TestFixtures.admin());
        service = new SystemSettingsService(repository, configService, auditService);
    }

    @AfterEach
    void tearDown() {
        TestFixtures.logout();
    }

    @Test
    void integerConfigRejectsNonNumericValue() {
        when(configService.list()).thenReturn(List.of(new ConfigItem(1, "consultation",
                "consultation.max_rounds", "10", "int", "最大轮数", 1L, LocalDateTime.now())));

        assertThatThrownBy(() -> service.updateConfig("consultation.max_rounds",
                new ConfigUpdateRequest("十轮")))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("整数");
        verify(configService, never()).update(anyString(), anyString(), anyLong());
    }

    @Test
    void roleMustRetainBasePermissions() {
        when(repository.roles()).thenReturn(List.of(
                new RolePermissionView(1, "patient", "患者",
                        List.of("consultation.use", "knowledge.read_published", "profile.self.manage"))));
        when(repository.countPermissionCodes(List.of("consultation.use"))).thenReturn(1);

        assertThatThrownBy(() -> service.updateRolePermissions("patient",
                new UpdateRolePermissionsRequest(List.of("consultation.use"))))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("必须保留");
        verify(repository, never()).replaceRolePermissions(anyLong(), any());
    }

    @Test
    void modelTimeoutIsValidated() {
        when(repository.modelExists(1)).thenReturn(true);

        assertThatThrownBy(() -> service.updateModel(1,
                new UpdateModelConfigRequest(10, new BigDecimal("0.4"), 1200,
                        new BigDecimal("3"), 5000)))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("超时时间");
        verify(repository, never()).updateModel(anyLong(), any(), any(), any(), any(), any());
    }

    @Test
    void demoModeWritesBooleanConfig() {
        when(configService.list()).thenReturn(List.of(new ConfigItem(8, "demo", "demo.mode",
                "true", "boolean", "演示模式", 1L, LocalDateTime.now())));

        service.setDemoMode(new com.chengming.med.modules.systemsettings.dto.DemoModeRequest(true));

        verify(configService).update("demo.mode", "true", 1L);
    }
}
