package com.chengming.med.controller;

import com.chengming.med.common.response.ApiResponse;
import com.chengming.med.common.response.PageResult;
import com.chengming.med.dto.healthconsult.HealthConsultRequest;
import com.chengming.med.dto.healthconsult.HealthConsultView;
import com.chengming.med.security.RequirePermission;
import com.chengming.med.service.HealthConsultationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/api/patient/health-consultations")
@RequirePermission("consultation.use")
public class HealthConsultationController {

    private final HealthConsultationService service;

    public HealthConsultationController(HealthConsultationService service) {
        this.service = service;
    }

    @PostMapping
    public ApiResponse<HealthConsultView> ask(@RequestBody HealthConsultRequest request) {
        return ApiResponse.ok(service.ask(request));
    }

    @GetMapping
    public ApiResponse<PageResult<HealthConsultView>> list(@RequestParam(defaultValue = "1") int page,
                                                           @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResponse.ok(service.listMine(page, pageSize));
    }

    @GetMapping("/{id}")
    public ApiResponse<HealthConsultView> detail(@PathVariable long id) {
        return ApiResponse.ok(service.getMine(id));
    }
}
