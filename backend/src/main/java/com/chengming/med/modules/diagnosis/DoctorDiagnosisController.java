package com.chengming.med.modules.diagnosis;

import com.chengming.med.common.api.ApiResponse;
import com.chengming.med.common.auth.RequirePermission;
import com.chengming.med.modules.diagnosis.dto.DiagnosisView;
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
