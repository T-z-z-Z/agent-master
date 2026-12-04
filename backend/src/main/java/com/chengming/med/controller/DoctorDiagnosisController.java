package com.chengming.med.controller;

import com.chengming.med.common.response.ApiResponse;
import com.chengming.med.dto.diagnosis.DiagnosisView;
import com.chengming.med.security.RequirePermission;
import com.chengming.med.service.DiagnosisService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/api/doctor")
@RequirePermission("consultation.process")
public class DoctorDiagnosisController {

    private final DiagnosisService service;

    public DoctorDiagnosisController(DiagnosisService service) {
        this.service = service;
    }

    @GetMapping("/consultations/{id}/diagnosis")
    public ApiResponse<DiagnosisView> diagnose(@PathVariable long id) {
        return ApiResponse.ok(service.diagnose(id));
    }
}
