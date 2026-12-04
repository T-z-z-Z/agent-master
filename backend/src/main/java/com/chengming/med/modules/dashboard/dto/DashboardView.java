package com.chengming.med.modules.dashboard.dto;

import java.util.List;

public record DashboardView(
        DashboardMetrics metrics,
        List<DashboardTrend> trends,
        List<DistributionItem> distributions,
        List<DoctorRankItem> doctorRanking,
        PlatformStatus platformStatus,
        int rangeDays
) {
}
