package com.chengming.med.repository;

import com.chengming.med.domain.modelmonitor.MonitorThresholds;
import com.chengming.med.dto.modelmonitor.BadCaseView;
import com.chengming.med.dto.modelmonitor.CallLogDetail;
import com.chengming.med.dto.modelmonitor.CallLogView;
import com.chengming.med.dto.modelmonitor.QualityReviewView;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;


@Repository
public class ModelMonitorRepository {

    private final JdbcTemplate jdbcTemplate;

    public ModelMonitorRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long count(String sql, Object... args) {
        Long total = jdbcTemplate.queryForObject(sql, Long.class, args);
        return total == null ? 0 : total;
    }

    public double averageLatency(Timestamp from) {
        Double value = jdbcTemplate.queryForObject("""
                SELECT COALESCE(AVG(latency_ms), 0) FROM model_call_log WHERE started_at >= ?
                """, Double.class, from);
        return value == null ? 0 : value;
    }

    public MonitorThresholds thresholds() {
        List<MonitorThresholds> rows = jdbcTemplate.query("""
                SELECT fail_rate_threshold, latency_threshold_ms FROM model_config
                WHERE status = 'active' ORDER BY is_default DESC, id ASC LIMIT 1
                """, (rs, rowNum) -> new MonitorThresholds(
                rs.getDouble("fail_rate_threshold"), rs.getLong("latency_threshold_ms")));
        return rows.isEmpty() ? new MonitorThresholds(3.0, 5000) : rows.get(0);
    }

    public List<CallLogView> calls(String scene, String status, int page, int pageSize) {
        StringBuilder sql = new StringBuilder("""
                SELECT l.id, l.scene, l.task_type, mc.model_name, l.started_at, l.latency_ms,
                       l.status, l.degraded, l.total_tokens, l.biz_type, l.biz_id, l.error_message
                FROM model_call_log l
                LEFT JOIN model_config mc ON mc.id = l.model_config_id
                WHERE 1 = 1
                """);
        List<Object> args = new ArrayList<>();
        if (scene != null && !scene.isBlank() && !"all".equals(scene)) {
            sql.append(" AND l.scene = ?");
            args.add(scene);
        }
        if (status != null && !status.isBlank() && !"all".equals(status)) {
            sql.append(" AND l.status = ?");
            args.add(status);
        }
        sql.append(" ORDER BY l.started_at DESC LIMIT ? OFFSET ?");
        args.add(pageSize);
        args.add((long) (page - 1) * pageSize);
        return jdbcTemplate.query(sql.toString(), this::mapCall, args.toArray());
    }

    public long countCalls(String scene, String status) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM model_call_log WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (scene != null && !scene.isBlank() && !"all".equals(scene)) {
            sql.append(" AND scene = ?");
            args.add(scene);
        }
        if (status != null && !status.isBlank() && !"all".equals(status)) {
            sql.append(" AND status = ?");
            args.add(status);
        }
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0 : total;
    }

    public CallLogDetail call(long id) {
        List<CallLogDetail> rows = jdbcTemplate.query("""
                SELECT l.id, l.scene, l.task_type, mc.model_name, l.started_at, l.finished_at,
                       l.latency_ms, l.status, l.degraded, l.prompt_tokens, l.completion_tokens,
                       l.total_tokens, l.biz_type, l.biz_id, l.input_digest, l.output_digest, l.error_message
                FROM model_call_log l
                LEFT JOIN model_config mc ON mc.id = l.model_config_id
                WHERE l.id = ?
                """, (rs, rowNum) -> new CallLogDetail(
                rs.getLong("id"), rs.getString("scene"), rs.getString("task_type"),
                rs.getString("model_name"), rs.getObject("started_at", LocalDateTime.class),
                rs.getObject("finished_at", LocalDateTime.class), rs.getLong("latency_ms"),
                rs.getString("status"), rs.getBoolean("degraded"), rs.getLong("prompt_tokens"),
                rs.getLong("completion_tokens"), rs.getLong("total_tokens"), rs.getString("biz_type"),
                rs.getObject("biz_id", Long.class), rs.getString("input_digest"),
                rs.getString("output_digest"), rs.getString("error_message")), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<CallLogView> sampleUnreviewed(int limit) {
        return jdbcTemplate.query("""
                SELECT l.id, l.scene, l.task_type, mc.model_name, l.started_at, l.latency_ms,
                       l.status, l.degraded, l.total_tokens, l.biz_type, l.biz_id, l.error_message
                FROM model_call_log l
                LEFT JOIN model_config mc ON mc.id = l.model_config_id
                LEFT JOIN quality_review qr ON qr.call_log_id = l.id
                WHERE qr.id IS NULL AND l.status = 'success'
                ORDER BY RAND() LIMIT ?
                """, this::mapCall, limit);
    }

    public List<QualityReviewView> qualityReviews(int page, int pageSize) {
        return jdbcTemplate.query("""
                SELECT qr.id, qr.call_log_id, l.scene, l.task_type, qr.score, qr.review_comment,
                       u.display_name AS reviewer_name, qr.reviewed_at
                FROM quality_review qr
                JOIN model_call_log l ON l.id = qr.call_log_id
                LEFT JOIN sys_user u ON u.id = qr.reviewer_id
                ORDER BY qr.reviewed_at DESC LIMIT ? OFFSET ?
                """, (rs, rowNum) -> new QualityReviewView(
                rs.getLong("id"), rs.getLong("call_log_id"), rs.getString("scene"),
                rs.getString("task_type"), rs.getInt("score"), rs.getString("review_comment"),
                rs.getString("reviewer_name"), rs.getObject("reviewed_at", LocalDateTime.class)),
                pageSize, (long) (page - 1) * pageSize);
    }

    public long countQualityReviews() {
        return count("SELECT COUNT(*) FROM quality_review");
    }

    public void upsertReview(long callLogId, int score, String comment, long reviewerId) {
        jdbcTemplate.update("""
                INSERT INTO quality_review (call_log_id, score, review_comment, reviewer_id, reviewed_at, created_at)
                VALUES (?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE score = VALUES(score), review_comment = VALUES(review_comment),
                    reviewer_id = VALUES(reviewer_id), reviewed_at = VALUES(reviewed_at)
                """, callLogId, score, comment, reviewerId,
                Timestamp.valueOf(LocalDateTime.now()), Timestamp.valueOf(LocalDateTime.now()));
    }

    public List<BadCaseView> badCases(String status, int page, int pageSize) {
        StringBuilder sql = new StringBuilder("""
                SELECT b.id, b.call_log_id, b.scene, b.issue, b.status,
                       c.display_name AS created_by_name, h.display_name AS handled_by_name,
                       b.created_at, b.handled_at
                FROM bad_case b
                LEFT JOIN sys_user c ON c.id = b.created_by
                LEFT JOIN sys_user h ON h.id = b.handled_by
                WHERE 1 = 1
                """);
        List<Object> args = new ArrayList<>();
        if (status != null && !status.isBlank() && !"all".equals(status)) {
            sql.append(" AND b.status = ?");
            args.add(status);
        }
        sql.append(" ORDER BY b.created_at DESC LIMIT ? OFFSET ?");
        args.add(pageSize);
        args.add((long) (page - 1) * pageSize);
        return jdbcTemplate.query(sql.toString(), this::mapBadCase, args.toArray());
    }

    public long countBadCases(String status) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM bad_case WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (status != null && !status.isBlank() && !"all".equals(status)) {
            sql.append(" AND status = ?");
            args.add(status);
        }
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0 : total;
    }

    public void insertBadCase(long callLogId, String scene, String issue, long createdBy) {
        jdbcTemplate.update("""
                INSERT INTO bad_case (call_log_id, scene, issue, status, created_by, created_at)
                VALUES (?, ?, ?, 'open', ?, ?)
                """, callLogId, scene, issue, createdBy, Timestamp.valueOf(LocalDateTime.now()));
    }

    public int resolveBadCase(long id, long handledBy) {
        return jdbcTemplate.update("""
                UPDATE bad_case SET status = 'resolved', handled_by = ?, handled_at = ?
                WHERE id = ? AND status = 'open'
                """, handledBy, Timestamp.valueOf(LocalDateTime.now()), id);
    }

    public String callScene(long callLogId) {
        List<String> rows = jdbcTemplate.queryForList(
                "SELECT scene FROM model_call_log WHERE id = ?", String.class, callLogId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private CallLogView mapCall(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new CallLogView(rs.getLong("id"), rs.getString("scene"), rs.getString("task_type"),
                rs.getString("model_name"), rs.getObject("started_at", LocalDateTime.class),
                rs.getLong("latency_ms"), rs.getString("status"), rs.getBoolean("degraded"),
                rs.getLong("total_tokens"), rs.getString("biz_type"),
                rs.getObject("biz_id", Long.class), rs.getString("error_message"));
    }

    private BadCaseView mapBadCase(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new BadCaseView(rs.getLong("id"), rs.getLong("call_log_id"), rs.getString("scene"),
                rs.getString("issue"), rs.getString("status"), rs.getString("created_by_name"),
                rs.getString("handled_by_name"), rs.getObject("created_at", LocalDateTime.class),
                rs.getObject("handled_at", LocalDateTime.class));
    }
}
