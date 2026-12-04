package com.chengming.med.controller;

import com.chengming.med.common.response.ApiResponse;
import com.chengming.med.dto.dashboard.DashboardView;
import com.chengming.med.security.RequirePermission;
import com.chengming.med.service.DashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/api/admin/dashboard")
@RequirePermission("admin.dashboard.view")
public class AdminDashboardController {

    private final DashboardService service;

    public AdminDashboardController(DashboardService service) {
        this.service = service;
    }

    @GetMapping("/overview")
    public ApiResponse<DashboardView> overview(@RequestParam(defaultValue = "7") int days) {
        return ApiResponse.ok(service.overview(days));
    }
}
