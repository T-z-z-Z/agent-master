package com.chengming.med.service;

import com.chengming.med.dto.demodata.DemoDataStatus;
import com.chengming.med.repository.DemoDataRepository;
import org.springframework.stereotype.Service;


/**
 * 演示数据状态：只读展示种子批次与当前数据量，不在运行时自动重建数据。
 */
@Service
public class DemoDataService {

    private final DemoDataRepository repository;
    private final SystemConfigService configService;

    public DemoDataService(DemoDataRepository repository, SystemConfigService configService) {
        this.repository = repository;
        this.configService = configService;
    }

    public DemoDataStatus status() {
        DemoDataRepository.SeedState state = repository.state();
        if (state == null) {
            return new DemoDataStatus("未初始化", 0, "missing", null, null,
                    repository.counts(), configService.getBoolean("demo.mode", false));
        }
        return new DemoDataStatus(state.seedKey(), state.seedVersion(), state.status(),
                state.seededAt(), state.detail(), repository.counts(),
                configService.getBoolean("demo.mode", false));
    }
}
