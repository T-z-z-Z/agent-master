package com.chengming.med.controller;

import com.chengming.med.common.response.ApiResponse;
import com.chengming.med.common.response.PageResult;
import com.chengming.med.dto.usermanagement.AdminUserView;
import com.chengming.med.dto.usermanagement.CreateStaffRequest;
import com.chengming.med.dto.usermanagement.DepartmentUpdateRequest;
import com.chengming.med.dto.usermanagement.PasswordResetResult;
import com.chengming.med.dto.usermanagement.UpdateUserStatusRequest;
import com.chengming.med.security.RequirePermission;
import com.chengming.med.service.AdminUserService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/api/admin/users")
@RequirePermission("admin.user.manage")
public class AdminUserController {

    private final AdminUserService service;

    public AdminUserController(AdminUserService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<PageResult<AdminUserView>> list(@RequestParam(required = false) String role,
                                                       @RequestParam(required = false) String keyword,
                                                       @RequestParam(required = false) String status,
                                                       @RequestParam(defaultValue = "1") int page,
                                                       @RequestParam(defaultValue = "20") int pageSize) {
        return ApiResponse.ok(service.list(role, keyword, status, page, pageSize));
    }

    @GetMapping("/{id}")
    public ApiResponse<AdminUserView> detail(@PathVariable long id) {
        return ApiResponse.ok(service.detail(id));
    }

    @PostMapping("/staff")
    public ApiResponse<AdminUserView> createStaff(@RequestBody CreateStaffRequest request) {
        return ApiResponse.ok(service.createStaff(request));
    }

    @PutMapping("/{id}/status")
    public ApiResponse<AdminUserView> updateStatus(@PathVariable long id,
                                                   @RequestBody UpdateUserStatusRequest request) {
        return ApiResponse.ok(service.updateStatus(id, request));
    }

    @PostMapping("/{id}/reset-password")
    public ApiResponse<PasswordResetResult> resetPassword(@PathVariable long id) {
        return ApiResponse.ok(service.resetPassword(id));
    }

    @PutMapping("/{id}/department")
    public ApiResponse<AdminUserView> updateDepartment(@PathVariable long id,
                                                       @RequestBody DepartmentUpdateRequest request) {
        return ApiResponse.ok(service.updateDepartment(id, request.departmentId()));
    }
}
