package com.chengming.med.dto.dashboard;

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
