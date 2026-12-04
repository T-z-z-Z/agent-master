package com.chengming.med.repository;

import com.chengming.med.dto.audit.AuditLogView;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;


@Repository
public class AuditRepository {

    private final JdbcTemplate jdbcTemplate;

    public AuditRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void insert(Long actorId, String actorName, String action, String targetType, Long targetId,
                       String beforeSummary, String afterSummary, String resultStatus,
                       String ip, String userAgent) {
        jdbcTemplate.update("""
                INSERT INTO sys_audit_log
                    (actor_id, actor_name, action, target_type, target_id, before_summary, after_summary,
                     result_status, ip, user_agent, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, actorId, actorName, action, targetType, targetId,
                beforeSummary, afterSummary, resultStatus, ip, userAgent, Timestamp.valueOf(LocalDateTime.now()));
    }

    public List<AuditLogView> query(Long actorId, String action, LocalDateTime from, LocalDateTime to,
                                    int page, int pageSize) {
        StringBuilder sql = new StringBuilder("""
                SELECT id, actor_id, actor_name, action, target_type, target_id, before_summary,
                       after_summary, result_status, ip, created_at
                FROM sys_audit_log WHERE 1 = 1
                """);
        List<Object> args = new ArrayList<>();
        if (actorId != null) {
            sql.append(" AND actor_id = ?");
            args.add(actorId);
        }
        if (action != null && !action.isBlank()) {
            sql.append(" AND action LIKE ?");
            args.add("%" + action.trim() + "%");
        }
        if (from != null) {
            sql.append(" AND created_at >= ?");
            args.add(Timestamp.valueOf(from));
        }
        if (to != null) {
            sql.append(" AND created_at <= ?");
            args.add(Timestamp.valueOf(to));
        }
        sql.append(" ORDER BY created_at DESC LIMIT ? OFFSET ?");
        args.add(pageSize);
        args.add((long) (page - 1) * pageSize);
        return jdbcTemplate.query(sql.toString(), (rs, rowNum) -> new AuditLogView(
                rs.getLong("id"),
                rs.getObject("actor_id", Long.class),
                rs.getString("actor_name"),
                rs.getString("action"),
                rs.getString("target_type"),
                rs.getObject("target_id", Long.class),
                rs.getString("before_summary"),
                rs.getString("after_summary"),
                rs.getString("result_status"),
                rs.getString("ip"),
                rs.getObject("created_at", LocalDateTime.class)
        ), args.toArray());
    }

    public long count(Long actorId, String action, LocalDateTime from, LocalDateTime to) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM sys_audit_log WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (actorId != null) {
            sql.append(" AND actor_id = ?");
            args.add(actorId);
        }
        if (action != null && !action.isBlank()) {
            sql.append(" AND action LIKE ?");
            args.add("%" + action.trim() + "%");
        }
        if (from != null) {
            sql.append(" AND created_at >= ?");
            args.add(Timestamp.valueOf(from));
        }
        if (to != null) {
            sql.append(" AND created_at <= ?");
            args.add(Timestamp.valueOf(to));
        }
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0 : total;
    }
}
