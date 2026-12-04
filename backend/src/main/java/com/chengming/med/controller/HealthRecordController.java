package com.chengming.med.controller;

import com.chengming.med.common.response.ApiResponse;
import com.chengming.med.common.response.PageResult;
import com.chengming.med.dto.healtharchive.CreateHealthRecordRequest;
import com.chengming.med.dto.healtharchive.HealthRecordView;
import com.chengming.med.dto.healtharchive.TrendPoint;
import com.chengming.med.security.RequirePermission;
import com.chengming.med.service.HealthArchiveService;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/api/patient/health-records")
@RequirePermission("profile.self.manage")
public class HealthRecordController {

    private final HealthArchiveService service;

    public HealthRecordController(HealthArchiveService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<PageResult<HealthRecordView>> list(@RequestParam(required = false) String metricType,
                                                          @RequestParam(defaultValue = "1") int page,
                                                          @RequestParam(defaultValue = "20") int pageSize) {
        return ApiResponse.ok(service.listRecords(metricType, page, pageSize));
    }

    @PostMapping
    public ApiResponse<HealthRecordView> add(@RequestBody CreateHealthRecordRequest request) {
        return ApiResponse.ok(service.addRecord(request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable long id) {
        service.deleteRecord(id);
        return ApiResponse.ok();
    }

    @GetMapping("/trends")
    public ApiResponse<List<TrendPoint>> trends(@RequestParam String metricType,
                                                @RequestParam(defaultValue = "30") int days) {
        return ApiResponse.ok(service.trends(metricType, days));
    }
}
