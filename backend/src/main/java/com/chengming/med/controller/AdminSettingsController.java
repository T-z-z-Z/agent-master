package com.chengming.med.controller;

import com.chengming.med.common.response.ApiResponse;
import com.chengming.med.dto.config.ConfigItem;
import com.chengming.med.dto.systemsettings.ConfigUpdateRequest;
import com.chengming.med.dto.systemsettings.DemoModeRequest;
import com.chengming.med.dto.systemsettings.ModelConfigView;
import com.chengming.med.dto.systemsettings.PermissionItem;
import com.chengming.med.dto.systemsettings.RolePermissionView;
import com.chengming.med.dto.systemsettings.UpdateModelConfigRequest;
import com.chengming.med.dto.systemsettings.UpdateRolePermissionsRequest;
import com.chengming.med.security.RequirePermission;
import com.chengming.med.service.SystemSettingsService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/api/admin/settings")
@RequirePermission("admin.settings.manage")
public class AdminSettingsController {

    private final SystemSettingsService service;

    public AdminSettingsController(SystemSettingsService service) {
        this.service = service;
    }

    @GetMapping("/configs")
    public ApiResponse<List<ConfigItem>> configs() {
        return ApiResponse.ok(service.configs());
    }

    @PutMapping("/configs/{key}")
    public ApiResponse<ConfigItem> updateConfig(@PathVariable String key,
                                                @RequestBody ConfigUpdateRequest request) {
        return ApiResponse.ok(service.updateConfig(key, request));
    }

    @GetMapping("/roles")
    public ApiResponse<List<RolePermissionView>> roles() {
        return ApiResponse.ok(service.roles());
    }

    @GetMapping("/permissions")
    public ApiResponse<List<PermissionItem>> permissions() {
        return ApiResponse.ok(service.permissions());
    }

    @PutMapping("/roles/{code}/permissions")
    public ApiResponse<RolePermissionView> updateRolePermissions(
            @PathVariable String code, @RequestBody UpdateRolePermissionsRequest request) {
        return ApiResponse.ok(service.updateRolePermissions(code, request));
    }

    @GetMapping("/models")
    public ApiResponse<List<ModelConfigView>> models() {
        return ApiResponse.ok(service.models());
    }

    @PutMapping("/models/{id}")
    public ApiResponse<Void> updateModel(@PathVariable long id,
                                         @RequestBody UpdateModelConfigRequest request) {
        service.updateModel(id, request);
        return ApiResponse.ok();
    }

    @PutMapping("/demo-mode")
    public ApiResponse<ConfigItem> demoMode(@RequestBody DemoModeRequest request) {
        return ApiResponse.ok(service.setDemoMode(request));
    }
}
