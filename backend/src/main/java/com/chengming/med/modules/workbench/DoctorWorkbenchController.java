package com.chengming.med.modules.workbench;

import com.chengming.med.common.api.ApiResponse;
import com.chengming.med.common.api.PageResult;
import com.chengming.med.common.auth.RequirePermission;
import com.chengming.med.modules.consultation.dto.ConsultationDetail;
import com.chengming.med.modules.workbench.dto.WorkQueueItem;
import com.chengming.med.modules.workbench.dto.WorkbenchStats;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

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
