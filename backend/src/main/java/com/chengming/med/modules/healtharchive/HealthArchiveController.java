package com.chengming.med.modules.healtharchive;

import com.chengming.med.common.api.ApiResponse;
import com.chengming.med.common.auth.RequirePermission;
import com.chengming.med.modules.healtharchive.dto.MedicalRecordView;
import com.chengming.med.modules.healtharchive.dto.ReportView;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/patient")
@RequirePermission("profile.self.manage")
public class HealthArchiveController {

    private final HealthArchiveService service;

    public HealthArchiveController(HealthArchiveService service) {
        this.service = service;
    }

    @GetMapping("/reports")
    public ApiResponse<List<ReportView>> reports() {
        return ApiResponse.ok(service.reports());
    }

    @GetMapping("/reports/{id}")
    public ApiResponse<ReportView> report(@PathVariable long id) {
        return ApiResponse.ok(service.report(id));
    }

    @GetMapping("/medical-records")
    public ApiResponse<List<MedicalRecordView>> medicalRecords() {
        return ApiResponse.ok(service.medicalRecords());
    }

    @GetMapping("/medical-records/{id}")
    public ApiResponse<MedicalRecordView> medicalRecord(@PathVariable long id) {
        return ApiResponse.ok(service.medicalRecord(id));
    }
}
