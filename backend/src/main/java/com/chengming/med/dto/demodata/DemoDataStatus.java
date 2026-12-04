package com.chengming.med.dto.demodata;

import java.time.LocalDateTime;
import java.util.Map;


public record DemoDataStatus(
        String seedKey,
        int seedVersion,
        String status,
        LocalDateTime seededAt,
        String detail,
        Map<String, Long> counts,
        boolean demoMode
) {
}
