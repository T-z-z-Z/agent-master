package com.chengming.med.modules.demodata;

import com.chengming.med.common.api.ApiResponse;
import com.chengming.med.modules.demodata.dto.DemoDataStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/demo")
public class DemoDataController {

    private final DemoDataService service;

    public DemoDataController(DemoDataService service) {
        this.service = service;
    }

    @GetMapping("/status")
    public ApiResponse<DemoDataStatus> status() {
        return ApiResponse.ok(service.status());
    }
}
