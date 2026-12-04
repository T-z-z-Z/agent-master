package com.chengming.med.controller;

import com.chengming.med.common.response.ApiResponse;
import com.chengming.med.dto.medicalrecord.MedicalRecordRequest;
import com.chengming.med.dto.medicalrecord.MedicalRecordView;
import com.chengming.med.dto.medicalrecord.RecordDraft;
import com.chengming.med.dto.medicalrecord.RecordHistoryView;
import com.chengming.med.security.RequirePermission;
import com.chengming.med.service.MedicalRecordService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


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
