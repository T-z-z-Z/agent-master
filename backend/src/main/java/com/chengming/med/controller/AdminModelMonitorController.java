package com.chengming.med.controller;

import com.chengming.med.common.response.ApiResponse;
import com.chengming.med.common.response.PageResult;
import com.chengming.med.dto.modelmonitor.BadCaseRequest;
import com.chengming.med.dto.modelmonitor.BadCaseView;
import com.chengming.med.dto.modelmonitor.CallLogDetail;
import com.chengming.med.dto.modelmonitor.CallLogView;
import com.chengming.med.dto.modelmonitor.MonitorMetrics;
import com.chengming.med.dto.modelmonitor.QualityReviewRequest;
import com.chengming.med.dto.modelmonitor.QualityReviewView;
import com.chengming.med.security.RequirePermission;
import com.chengming.med.service.ModelMonitorService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/api/admin/monitor")
@RequirePermission("admin.monitor.view")
public class AdminModelMonitorController {

    private final ModelMonitorService service;

    public AdminModelMonitorController(ModelMonitorService service) {
        this.service = service;
    }

    @GetMapping("/overview")
    public ApiResponse<MonitorMetrics> overview(@RequestParam(defaultValue = "7") int days) {
        return ApiResponse.ok(service.overview(days));
    }

    @GetMapping("/calls")
    public ApiResponse<PageResult<CallLogView>> calls(@RequestParam(required = false) String scene,
                                                      @RequestParam(required = false) String status,
                                                      @RequestParam(defaultValue = "1") int page,
                                                      @RequestParam(defaultValue = "20") int pageSize) {
        return ApiResponse.ok(service.calls(scene, status, page, pageSize));
    }

    @GetMapping("/calls/{id}")
    public ApiResponse<CallLogDetail> call(@PathVariable long id) {
        return ApiResponse.ok(service.call(id));
    }

    @GetMapping("/sample")
    public ApiResponse<List<CallLogView>> sample() {
        return ApiResponse.ok(service.sample());
    }

    @PostMapping("/calls/{id}/review")
    public ApiResponse<Void> review(@PathVariable long id, @RequestBody QualityReviewRequest request) {
        service.review(id, request);
        return ApiResponse.ok();
    }

    @GetMapping("/quality")
    public ApiResponse<PageResult<QualityReviewView>> quality(@RequestParam(defaultValue = "1") int page,
                                                             @RequestParam(defaultValue = "20") int pageSize) {
        return ApiResponse.ok(service.qualityReviews(page, pageSize));
    }

    @GetMapping("/bad-cases")
    public ApiResponse<PageResult<BadCaseView>> badCases(@RequestParam(required = false) String status,
                                                         @RequestParam(defaultValue = "1") int page,
                                                         @RequestParam(defaultValue = "20") int pageSize) {
        return ApiResponse.ok(service.badCases(status, page, pageSize));
    }

    @PostMapping("/bad-cases")
    public ApiResponse<Void> markBadCase(@RequestBody BadCaseRequest request) {
        service.markBadCase(request);
        return ApiResponse.ok();
    }

    @PostMapping("/bad-cases/{id}/resolve")
    public ApiResponse<Void> resolve(@PathVariable long id) {
        service.resolveBadCase(id);
        return ApiResponse.ok();
    }
}
