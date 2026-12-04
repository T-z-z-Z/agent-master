package com.chengming.med.controller;

import com.chengming.med.common.response.ApiResponse;
import com.chengming.med.dto.user.PatientProfileView;
import com.chengming.med.dto.user.UpdatePatientProfileRequest;
import com.chengming.med.security.RequirePermission;
import com.chengming.med.service.PatientProfileService;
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
