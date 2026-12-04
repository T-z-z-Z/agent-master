package com.chengming.med.modules.medicalrecord;

import com.chengming.med.common.api.ApiResponse;
import com.chengming.med.common.auth.RequirePermission;
import com.chengming.med.modules.medicalrecord.dto.MedicalRecordRequest;
import com.chengming.med.modules.medicalrecord.dto.MedicalRecordView;
import com.chengming.med.modules.medicalrecord.dto.RecordDraft;
import com.chengming.med.modules.medicalrecord.dto.RecordHistoryView;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/doctor/consultations/{consultationId}/record")
@RequirePermission("consultation.process")
public class MedicalRecordController {

    private final MedicalRecordService service;

    public MedicalRecordController(MedicalRecordService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<MedicalRecordView> get(@PathVariable long consultationId) {
        return ApiResponse.ok(service.getRecord(consultationId));
    }

    @PostMapping("/draft")
    public ApiResponse<RecordDraft> draft(@PathVariable long consultationId) {
        return ApiResponse.ok(service.draft(consultationId));
    }

    @PutMapping
    public ApiResponse<MedicalRecordView> save(@PathVariable long consultationId,
                                               @RequestBody MedicalRecordRequest request) {
        return ApiResponse.ok(service.save(consultationId, request));
    }

    @GetMapping("/history")
    public ApiResponse<List<RecordHistoryView>> history(@PathVariable long consultationId) {
        return ApiResponse.ok(service.history(consultationId));
    }
}
