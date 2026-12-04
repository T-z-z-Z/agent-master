package com.chengming.med.modules.modelmonitor;

import com.chengming.med.common.api.PageResult;
import com.chengming.med.common.audit.AuditService;
import com.chengming.med.common.auth.CurrentUser;
import com.chengming.med.common.auth.UserContext;
import com.chengming.med.common.config.SystemConfigService;
import com.chengming.med.common.error.AppException;
import com.chengming.med.modules.modelmonitor.dto.BadCaseRequest;
import com.chengming.med.modules.modelmonitor.dto.BadCaseView;
import com.chengming.med.modules.modelmonitor.dto.CallLogDetail;
import com.chengming.med.modules.modelmonitor.dto.CallLogView;
import com.chengming.med.modules.modelmonitor.dto.MonitorMetrics;
import com.chengming.med.modules.modelmonitor.dto.QualityReviewRequest;
import com.chengming.med.modules.modelmonitor.dto.QualityReviewView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;

/**
 * 模型监控：调用统计、质量评分与坏例库。统计口径与看板统一来自 model_call_log。
 */
@Service
public class ModelMonitorService {

    private final ModelMonitorRepository repository;
    private final SystemConfigService configService;
    private final AuditService auditService;

    public ModelMonitorService(ModelMonitorRepository repository,
                               SystemConfigService configService,
                               AuditService auditService) {
        this.repository = repository;
        this.configService = configService;
        this.auditService = auditService;
    }

    public MonitorMetrics overview(int days) {
        int range = days == 30 ? 30 : 7;
        Timestamp from = Timestamp.valueOf(LocalDate.now().minusDays(range - 1L).atStartOfDay());
        long success = repository.count(
                "SELECT COUNT(*) FROM model_call_log WHERE started_at >= ? AND status = 'success'", from);
        long failed = repository.count(
                "SELECT COUNT(*) FROM model_call_log WHERE started_at >= ? AND status = 'failed'", from);
        long degraded = repository.count(
                "SELECT COUNT(*) FROM model_call_log WHERE started_at >= ? AND status = 'degraded'", from);
        long total = success + failed + degraded;
        long todayCalls = repository.count(
                "SELECT COUNT(*) FROM model_call_log WHERE started_at >= ?",
                Timestamp.valueOf(LocalDate.now().atStartOfDay()));
        long effective = success + failed;
        double successRate = effective == 0 ? 0 : round(success * 100.0 / effective);
        double failureRate = effective == 0 ? 0 : round(failed * 100.0 / effective);
        double degradedRate = total == 0 ? 0 : round(degraded * 100.0 / total);
        long avgLatency = Math.round(repository.averageLatency(from));

        MonitorThresholds thresholds = repository.thresholds();
        String alert = null;
        if (failureRate > thresholds.failRate()) {
            alert = "失败率 " + failureRate + "% 已超过阈值 " + thresholds.failRate() + "%";
        } else if (avgLatency > thresholds.latencyMs()) {
            alert = "平均耗时 " + avgLatency + "ms 已超过阈值 " + thresholds.latencyMs() + "ms";
        }
        return new MonitorMetrics(total, success, failed, degraded, successRate, failureRate,
                degradedRate, avgLatency, todayCalls, alert);
    }

    public PageResult<CallLogView> calls(String scene, String status, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(pageSize, 100));
        return PageResult.of(repository.calls(scene, status, safePage, safeSize),
                repository.countCalls(scene, status), safePage, safeSize);
    }

    public CallLogDetail call(long id) {
        CallLogDetail detail = repository.call(id);
        if (detail == null) {
            throw AppException.notFound("调用记录不存在");
        }
        return detail;
    }

    public List<CallLogView> sample() {
        int size = Math.max(1, Math.min(configService.getInt("ai.quality_sample_size", 5), 20));
        return repository.sampleUnreviewed(size);
    }

    @Transactional
    public void review(long callLogId, QualityReviewRequest request) {
        CurrentUser admin = UserContext.require();
        if (request == null || request.score() == null || request.score() < 1 || request.score() > 5) {
            throw AppException.badRequest("评分需在 1-5 分之间");
        }
        String comment = request.comment() == null ? null : request.comment().trim();
        if (comment != null && comment.length() > 512) {
            throw AppException.badRequest("评语不能超过 512 个字符");
        }
        if (repository.call(callLogId) == null) {
            throw AppException.notFound("调用记录不存在");
        }
        repository.upsertReview(callLogId, request.score(), comment, admin.id());
        auditService.record("model.review", "model_call_log", callLogId, null,
                "{\"score\":" + request.score() + "}");
    }

    public PageResult<QualityReviewView> qualityReviews(int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(pageSize, 100));
        return PageResult.of(repository.qualityReviews(safePage, safeSize),
                repository.countQualityReviews(), safePage, safeSize);
    }

    public PageResult<BadCaseView> badCases(String status, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(pageSize, 100));
        return PageResult.of(repository.badCases(status, safePage, safeSize),
                repository.countBadCases(status), safePage, safeSize);
    }

    @Transactional
    public void markBadCase(BadCaseRequest request) {
        CurrentUser admin = UserContext.require();
        if (request == null || request.callLogId() == null) {
            throw AppException.badRequest("请选择需要标记的调用记录");
        }
        String issue = request.issue() == null ? "" : request.issue().trim();
        if (issue.length() < 5 || issue.length() > 512) {
            throw AppException.badRequest("问题描述需在 5-512 个字符之间");
        }
        String scene = repository.callScene(request.callLogId());
        if (scene == null) {
            throw AppException.notFound("调用记录不存在");
        }
        repository.insertBadCase(request.callLogId(), scene, issue, admin.id());
        auditService.record("bad_case.mark", "model_call_log", request.callLogId(), null,
                "{\"status\":\"open\"}");
    }

    @Transactional
    public void resolveBadCase(long id) {
        CurrentUser admin = UserContext.require();
        int updated = repository.resolveBadCase(id, admin.id());
        if (updated == 0) {
            throw AppException.conflict("坏例不存在或已处理");
        }
        auditService.record("bad_case.resolve", "bad_case", id, "{\"status\":\"open\"}",
                "{\"status\":\"resolved\"}");
    }

    private double round(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
