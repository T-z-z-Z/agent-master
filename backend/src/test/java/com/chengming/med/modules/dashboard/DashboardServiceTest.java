package com.chengming.med.modules.dashboard;

import com.chengming.med.common.config.SystemConfigService;
import com.chengming.med.modules.dashboard.dto.DistributionItem;
import com.chengming.med.modules.dashboard.dto.DoctorRankItem;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DashboardServiceTest {

    @Test
    void overviewComputesRatesAndFillsTrendGaps() {
        SystemConfigService config = mock(SystemConfigService.class);
        when(config.getInt("consultation.pending_timeout_hours", 72)).thenReturn(72);
        when(config.getBoolean("demo.mode", false)).thenReturn(false);

        DashboardRepository repository = new DashboardRepository(null) {
            @Override
            public long count(String sql, Object... args) {
                if (sql.contains("risk_level = 'high'")) return 1;
                if (sql.contains("status = 'pending'")) return 4;
                if (sql.contains("status = 'completed'")) return 20;
                if (sql.contains("status IN ('pending'")) return 25;
                if (sql.contains("degraded = 1")) return 2;
                if (sql.contains("model_call_log")) return 10;
                if (sql.contains("doctor_profile")) return 3;
                if (sql.contains("knowledge_item")) return 8;
                if (sql.contains("role_type = 'patient'")) return 5;
                if (sql.contains("bad_case")) return 2;
                return 12;
            }

            @Override
            public double averageLatencyToday() {
                return 1200;
            }

            @Override
            public Map<String, Long> consultationTrend(int days) {
                return Map.of(LocalDate.now().toString(), 12L);
            }

            @Override
            public Map<String, Long> aiCallTrend(int days) {
                return Map.of(LocalDate.now().toString(), 10L);
            }

            @Override
            public Map<String, Long> completedTrend(int days) {
                return Map.of(LocalDate.now().toString(), 4L);
            }

            @Override
            public List<DistributionItem> symptomDistribution(int days) {
                return List.of(new DistributionItem("呼吸系统", 9));
            }

            @Override
            public List<DoctorRankItem> doctorRanking(int days) {
                return List.of(new DoctorRankItem(2, "周砚", "呼吸内科", 8));
            }

            @Override
            public long overduePending(int timeoutHours) {
                return 1;
            }
        };

        DashboardService service = new DashboardService(repository, config, "mock");
        var view = service.overview(30);

        assertThat(view.metrics().completionRate()).isEqualTo(80.0);
        assertThat(view.metrics().degradedRate()).isEqualTo(20.0);
        assertThat(view.metrics().avgLatencyMs()).isEqualTo(1200);
        assertThat(view.trends()).hasSize(30);
        assertThat(view.trends().get(29).date()).isEqualTo(LocalDate.now().toString());
        assertThat(view.trends().get(29).consultations()).isEqualTo(12);
        assertThat(view.rangeDays()).isEqualTo(30);
        assertThat(view.platformStatus().highRiskPending()).isEqualTo(1);
    }
}
