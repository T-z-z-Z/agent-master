package com.chengming.med.modules.dashboard;

import com.chengming.med.common.config.SystemConfigService;
import com.chengming.med.modules.dashboard.dto.DashboardMetrics;
import com.chengming.med.modules.dashboard.dto.DashboardTrend;
import com.chengming.med.modules.dashboard.dto.DashboardView;
import com.chengming.med.modules.dashboard.dto.PlatformStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 管理端数据看板。统计口径统一来自业务表与 model_call_log，降级调用不计入成功率。
 */
@Service
public class DashboardService {

    private final DashboardRepository repository;
    private final SystemConfigService configService;
    private final String aiProvider;

    public DashboardService(DashboardRepository repository,
                            SystemConfigService configService,
                            @Value("${app.ai.provider:mock}") String aiProvider) {
        this.repository = repository;
        this.configService = configService;
        this.aiProvider = aiProvider;
    }

    public DashboardView overview(int days) {
        int rangeDays = days == 30 ? 30 : 7;
        Timestamp today = Timestamp.valueOf(LocalDate.now().atStartOfDay());
        Timestamp rangeStart = Timestamp.valueOf(LocalDate.now().minusDays(rangeDays - 1L).atStartOfDay());

        long todayConsultations = repository.count(
                "SELECT COUNT(*) FROM consultation WHERE created_at >= ?", today);
        long pending = repository.count(
                "SELECT COUNT(*) FROM consultation WHERE status = 'pending'");
        long completed = repository.count(
                "SELECT COUNT(*) FROM consultation WHERE status = 'completed'");
        long submitted = repository.count("""
                SELECT COUNT(*) FROM consultation
                WHERE status IN ('pending', 'processing', 'completed', 'closed')
                """);
        double completionRate = submitted == 0 ? 0 : round(completed * 100.0 / submitted);
        long aiCallsToday = repository.count(
                "SELECT COUNT(*) FROM model_call_log WHERE started_at >= ?", today);
        long degradedToday = repository.count(
                "SELECT COUNT(*) FROM model_call_log WHERE started_at >= ? AND degraded = 1", today);
        double degradedRate = aiCallsToday == 0 ? 0 : round(degradedToday * 100.0 / aiCallsToday);
        long avgLatency = Math.round(repository.averageLatencyToday());
        long onlineDoctors = repository.count("""
                SELECT COUNT(*) FROM doctor_profile dp JOIN sys_user u ON u.id = dp.user_id
                WHERE dp.work_status = 'online' AND u.status = 'active'
                """);
        long publishedKnowledge = repository.count(
                "SELECT COUNT(*) FROM knowledge_item WHERE status = 'published'");
        long newPatients = repository.count("""
                SELECT COUNT(*) FROM sys_user WHERE role_type = 'patient' AND status <> 'deleted'
                  AND created_at >= ?
                """, rangeStart);

        DashboardMetrics metrics = new DashboardMetrics(todayConsultations, pending, completed,
                completionRate, aiCallsToday, degradedRate, avgLatency, onlineDoctors,
                publishedKnowledge, newPatients);

        Map<String, Long> consultations = repository.consultationTrend(rangeDays);
        Map<String, Long> aiCalls = repository.aiCallTrend(rangeDays);
        Map<String, Long> completions = repository.completedTrend(rangeDays);
        List<DashboardTrend> trends = new ArrayList<>();
        for (int i = rangeDays - 1; i >= 0; i--) {
            String date = LocalDate.now().minusDays(i).toString();
            trends.add(new DashboardTrend(date,
                    consultations.getOrDefault(date, 0L),
                    aiCalls.getOrDefault(date, 0L),
                    completions.getOrDefault(date, 0L)));
        }

        long highRiskPending = repository.count("""
                SELECT COUNT(*) FROM consultation WHERE status = 'pending' AND risk_level = 'high'
                """);
        long overdueHours = configService.getInt("consultation.pending_timeout_hours", 72);
        long overduePending = repository.overduePending((int) overdueHours);
        long openBadCases = repository.count("SELECT COUNT(*) FROM bad_case WHERE status = 'open'");
        PlatformStatus platformStatus = new PlatformStatus(highRiskPending, overduePending,
                openBadCases, configService.getBoolean("demo.mode", false), aiProvider);

        return new DashboardView(metrics, trends, repository.symptomDistribution(rangeDays),
                repository.doctorRanking(rangeDays), platformStatus, rangeDays);
    }

    private double round(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
