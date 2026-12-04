package com.chengming.med.controller;

import com.chengming.med.common.response.ApiResponse;
import com.chengming.med.common.response.PageResult;
import com.chengming.med.dto.consultation.ConsultationDetail;
import com.chengming.med.dto.workbench.WorkQueueItem;
import com.chengming.med.dto.workbench.WorkbenchStats;
import com.chengming.med.security.RequirePermission;
import com.chengming.med.service.WorkbenchService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/api/doctor")
@RequirePermission("consultation.process")
public class DoctorWorkbenchController {

    private final WorkbenchService service;

    public DoctorWorkbenchController(WorkbenchService service) {
        this.service = service;
    }

    @GetMapping("/workbench/stats")
    public ApiResponse<WorkbenchStats> stats() {
        return ApiResponse.ok(service.stats());
    }

    @GetMapping("/workbench/pending")
    public ApiResponse<PageResult<WorkQueueItem>> pending(@RequestParam(required = false) String risk,
                                                          @RequestParam(defaultValue = "1") int page,
                                                          @RequestParam(defaultValue = "20") int pageSize) {
        return ApiResponse.ok(service.pending(risk, page, pageSize));
    }

    @GetMapping("/workbench/processing")
    public ApiResponse<List<WorkQueueItem>> processing() {
        return ApiResponse.ok(service.processing());
    }

    @GetMapping("/consultations/{id}")
    public ApiResponse<ConsultationDetail> detail(@PathVariable long id) {
        return ApiResponse.ok(service.detail(id));
    }

    @PostMapping("/consultations/{id}/accept")
    public ApiResponse<ConsultationDetail> accept(@PathVariable long id) {
        return ApiResponse.ok(service.accept(id));
    }
}
