package com.chengming.med.modules.systemsettings;

import com.chengming.med.common.audit.AuditService;
import com.chengming.med.common.auth.CurrentUser;
import com.chengming.med.common.auth.UserContext;
import com.chengming.med.common.config.ConfigItem;
import com.chengming.med.common.config.SystemConfigService;
import com.chengming.med.common.error.AppException;
import com.chengming.med.modules.systemsettings.dto.ConfigUpdateRequest;
import com.chengming.med.modules.systemsettings.dto.DemoModeRequest;
import com.chengming.med.modules.systemsettings.dto.ModelConfigView;
import com.chengming.med.modules.systemsettings.dto.PermissionItem;
import com.chengming.med.modules.systemsettings.dto.RolePermissionView;
import com.chengming.med.modules.systemsettings.dto.UpdateModelConfigRequest;
import com.chengming.med.modules.systemsettings.dto.UpdateRolePermissionsRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

/**
 * 管理端系统设置：参数、权限、模型阈值与演示模式开关。
 */
@Service
public class SystemSettingsService {

    private static final Set<String> PATIENT_REQUIRED = Set.of(
            "consultation.use", "knowledge.read_published", "profile.self.manage");
    private static final Set<String> DOCTOR_REQUIRED = Set.of(
            "consultation.process", "knowledge.read_published", "profile.self.manage");
    private static final Set<String> SUPER_ADMIN_REQUIRED = Set.of(
            "admin.dashboard.view", "admin.user.manage", "admin.knowledge.manage",
            "admin.monitor.view", "admin.settings.manage", "admin.audit.view");

    private final SystemSettingsRepository repository;
    private final SystemConfigService configService;
    private final AuditService auditService;

    public SystemSettingsService(SystemSettingsRepository repository,
                                 SystemConfigService configService,
                                 AuditService auditService) {
        this.repository = repository;
        this.configService = configService;
        this.auditService = auditService;
    }

    public List<ConfigItem> configs() {
        return configService.list();
    }

    @Transactional
    public ConfigItem updateConfig(String key, ConfigUpdateRequest request) {
        if (request == null || request.value() == null) {
            throw AppException.badRequest("配置值不能为空");
        }
        ConfigItem item = configService.list().stream()
                .filter(config -> config.key().equals(key))
                .findFirst()
                .orElseThrow(() -> AppException.notFound("配置项不存在"));
        String value = request.value().trim();
        validateValue(item.valueType(), value);
        configService.update(key, value, UserContext.require().id());
        auditService.record("settings.config.update", "system_config", item.id(),
                "{\"value\":\"" + escape(item.value()) + "\"}",
                "{\"value\":\"" + escape(value) + "\"}");
        return configService.list().stream().filter(config -> config.key().equals(key))
                .findFirst().orElse(item);
    }

    public List<RolePermissionView> roles() {
        return repository.roles();
    }

    public List<PermissionItem> permissions() {
        return repository.permissions();
    }

    @Transactional
    public RolePermissionView updateRolePermissions(String roleCode, UpdateRolePermissionsRequest request) {
        if (request == null || request.permissions() == null) {
            throw AppException.badRequest("权限列表不能为空");
        }
        List<String> codes = request.permissions().stream().filter(c -> c != null && !c.isBlank())
                .distinct().toList();
        if (repository.countPermissionCodes(codes) != codes.size()) {
            throw AppException.badRequest("存在无效的权限编码");
        }
        RolePermissionView role = repository.roles().stream()
                .filter(item -> item.code().equals(roleCode))
                .findFirst()
                .orElseThrow(() -> AppException.notFound("角色不存在"));
        requireRolePermissions(role.code(), codes);
        repository.replaceRolePermissions(role.id(), codes);
        auditService.record("settings.role.permissions", "sys_role", role.id(), null,
                "{\"permissions\":" + codes.size() + "}");
        return repository.roles().stream().filter(item -> item.id() == role.id()).findFirst().orElse(role);
    }

    public List<ModelConfigView> models() {
        return repository.models();
    }

    @Transactional
    public void updateModel(long id, UpdateModelConfigRequest request) {
        if (request == null || !repository.modelExists(id)) {
            throw AppException.notFound("模型配置不存在");
        }
        if (request.timeoutMs() != null && (request.timeoutMs() < 1000 || request.timeoutMs() > 120000)) {
            throw AppException.badRequest("超时时间需在 1000-120000 毫秒之间");
        }
        if (request.temperature() != null && (request.temperature().compareTo(BigDecimal.ZERO) < 0
                || request.temperature().compareTo(new BigDecimal("2")) > 0)) {
            throw AppException.badRequest("温度需在 0-2 之间");
        }
        if (request.maxTokens() != null && (request.maxTokens() < 100 || request.maxTokens() > 8000)) {
            throw AppException.badRequest("最大 Token 需在 100-8000 之间");
        }
        if (request.failRateThreshold() != null && (request.failRateThreshold().compareTo(BigDecimal.ZERO) < 0
                || request.failRateThreshold().compareTo(new BigDecimal("100")) > 0)) {
            throw AppException.badRequest("失败率阈值需在 0-100 之间");
        }
        if (request.latencyThresholdMs() != null
                && (request.latencyThresholdMs() < 100 || request.latencyThresholdMs() > 120000)) {
            throw AppException.badRequest("耗时阈值需在 100-120000 毫秒之间");
        }
        repository.updateModel(id, request.timeoutMs(), request.temperature(), request.maxTokens(),
                request.failRateThreshold(), request.latencyThresholdMs());
        auditService.record("settings.model.update", "model_config", id, null, null);
    }

    @Transactional
    public ConfigItem setDemoMode(DemoModeRequest request) {
        if (request == null || request.enabled() == null) {
            throw AppException.badRequest("请指定演示模式状态");
        }
        configService.update("demo.mode", Boolean.toString(request.enabled()), currentUserId());
        auditService.record("settings.demo_mode", "system_config", null, null,
                "{\"enabled\":" + request.enabled() + "}");
        return configService.list().stream().filter(item -> "demo.mode".equals(item.key()))
                .findFirst().orElse(null);
    }

    private void validateValue(String type, String value) {
        switch (type == null ? "string" : type) {
            case "int" -> {
                try {
                    if (Integer.parseInt(value) < 0) {
                        throw AppException.badRequest("配置值不能为负数");
                    }
                } catch (NumberFormatException ex) {
                    throw AppException.badRequest("配置值必须为整数");
                }
            }
            case "decimal" -> {
                try {
                    new BigDecimal(value);
                } catch (NumberFormatException ex) {
                    throw AppException.badRequest("配置值必须为数字");
                }
            }
            case "boolean" -> {
                if (!"true".equalsIgnoreCase(value) && !"false".equalsIgnoreCase(value)) {
                    throw AppException.badRequest("配置值必须为 true 或 false");
                }
            }
            default -> {
                if (value.length() > 2000) {
                    throw AppException.badRequest("配置值过长");
                }
            }
        }
    }

    private void requireRolePermissions(String roleCode, List<String> codes) {
        Set<String> required = switch (roleCode) {
            case "patient" -> PATIENT_REQUIRED;
            case "doctor" -> DOCTOR_REQUIRED;
            case "admin_super" -> SUPER_ADMIN_REQUIRED;
            default -> Set.of();
        };
        for (String permission : required) {
            if (!codes.contains(permission)) {
                throw AppException.conflict("角色 " + roleCode + " 必须保留基础权限：" + permission);
            }
        }
    }

    private Long currentUserId() {
        CurrentUser user = UserContext.require();
        return user.id();
    }

    private String escape(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
