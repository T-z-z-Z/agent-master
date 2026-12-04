package com.chengming.med.modules.user;

import com.chengming.med.common.api.ApiResponse;
import com.chengming.med.common.auth.RequirePermission;
import com.chengming.med.modules.user.dto.PatientProfileView;
import com.chengming.med.modules.user.dto.UpdatePatientProfileRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/patient/profile")
@RequirePermission("profile.self.manage")
public class PatientProfileController {

    private final PatientProfileService service;

    public PatientProfileController(PatientProfileService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<PatientProfileView> get() {
        return ApiResponse.ok(service.getMyProfile());
    }

    @PutMapping
    public ApiResponse<PatientProfileView> update(@RequestBody UpdatePatientProfileRequest request) {
        return ApiResponse.ok(service.updateMyProfile(request));
    }
}
