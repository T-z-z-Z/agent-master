package com.chengming.med.modules.doctorsettings;

import com.chengming.med.common.api.ApiResponse;
import com.chengming.med.common.auth.RequirePermission;
import com.chengming.med.modules.doctorsettings.dto.DepartmentView;
import com.chengming.med.modules.doctorsettings.dto.DoctorProfileView;
import com.chengming.med.modules.doctorsettings.dto.UpdateDoctorProfileRequest;
import com.chengming.med.modules.doctorsettings.dto.WorkStatusRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/doctor/settings")
@RequirePermission("profile.self.manage")
public class DoctorSettingsController {

    private final DoctorSettingsService service;

    public DoctorSettingsController(DoctorSettingsService service) {
        this.service = service;
    }

    @GetMapping("/profile")
    public ApiResponse<DoctorProfileView> profile() {
        return ApiResponse.ok(service.profile());
    }

    @PutMapping("/profile")
    public ApiResponse<DoctorProfileView> updateProfile(@RequestBody UpdateDoctorProfileRequest request) {
        return ApiResponse.ok(service.updateProfile(request));
    }

    @PutMapping("/work-status")
    public ApiResponse<DoctorProfileView> updateWorkStatus(@RequestBody WorkStatusRequest request) {
        return ApiResponse.ok(service.updateWorkStatus(request));
    }

    @GetMapping("/departments")
    public ApiResponse<List<DepartmentView>> departments() {
        return ApiResponse.ok(service.departments());
    }
}
