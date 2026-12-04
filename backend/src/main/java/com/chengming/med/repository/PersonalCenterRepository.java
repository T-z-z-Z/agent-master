package com.chengming.med.repository;

import com.chengming.med.domain.personal.FavoriteRow;
import com.chengming.med.domain.personal.FavoriteTarget;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;


@Repository
public class PersonalCenterRepository {

    private final JdbcTemplate jdbcTemplate;

    public PersonalCenterRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<FavoriteRow> favorites(long userId, String targetType) {
        StringBuilder sql = new StringBuilder(
                "SELECT id, target_type, target_id, created_at FROM favorite WHERE user_id = ?");
        List<Object> args = new ArrayList<>();
        args.add(userId);
        if (targetType != null && !targetType.isBlank() && !"all".equals(targetType)) {
            sql.append(" AND target_type = ?");
            args.add(targetType);
        }
        sql.append(" ORDER BY created_at DESC");
        return jdbcTemplate.query(sql.toString(), (rs, rowNum) -> new FavoriteRow(
                rs.getLong("id"), rs.getString("target_type"), rs.getLong("target_id"),
                rs.getObject("created_at", LocalDateTime.class)), args.toArray());
    }

    public long favoriteCount(long userId) {
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM favorite WHERE user_id = ?", Long.class, userId);
        return total == null ? 0 : total;
    }

    public boolean favoriteExists(long userId, String targetType, long targetId) {
        Long count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM favorite WHERE user_id = ? AND target_type = ? AND target_id = ?
                """, Long.class, userId, targetType, targetId);
        return count != null && count > 0;
    }

    public long insertFavorite(long userId, String targetType, long targetId) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO favorite (user_id, target_type, target_id, created_at) VALUES (?, ?, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, userId);
            ps.setString(2, targetType);
            ps.setLong(3, targetId);
            ps.setTimestamp(4, Timestamp.valueOf(LocalDateTime.now()));
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0 : key.longValue();
    }

    public int deleteFavorite(long id, long userId) {
        return jdbcTemplate.update("DELETE FROM favorite WHERE id = ? AND user_id = ?", id, userId);
    }

    public FavoriteTarget favoriteTarget(long userId, String targetType, long targetId) {
        return switch (targetType) {
            case "knowledge" -> targetKnowledge(targetId);
            case "health_consultation" -> targetHealthConsultation(userId, targetId);
            case "medical_record" -> targetMedicalRecord(userId, targetId);
            default -> null;
        };
    }

    private FavoriteTarget targetKnowledge(long id) {
        List<FavoriteTarget> rows = jdbcTemplate.query("""
                SELECT title, summary, status FROM knowledge_item WHERE id = ?
                """, (rs, rowNum) -> new FavoriteTarget(
                rs.getString("title"), rs.getString("summary"), rs.getString("status"),
                "published".equals(rs.getString("status"))), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private FavoriteTarget targetHealthConsultation(long userId, long id) {
        List<FavoriteTarget> rows = jdbcTemplate.query("""
                SELECT question, answer FROM health_consultation WHERE id = ? AND patient_id = ?
                """, (rs, rowNum) -> new FavoriteTarget(
                rs.getString("question"), excerpt(rs.getString("answer")), "active", true), userId, id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private FavoriteTarget targetMedicalRecord(long userId, long id) {
        List<FavoriteTarget> rows = jdbcTemplate.query("""
                SELECT chief_complaint, diagnosis_opinion, status FROM medical_record
                WHERE id = ? AND patient_id = ?
                """, (rs, rowNum) -> new FavoriteTarget(
                rs.getString("chief_complaint"), rs.getString("diagnosis_opinion"),
                rs.getString("status"), "published".equals(rs.getString("status"))), id, userId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public long countConsultations(long userId) {
        return count("SELECT COUNT(*) FROM consultation WHERE patient_id = ?", userId);
    }

    public long countHealthRecords(long userId) {
        return count("SELECT COUNT(*) FROM health_record WHERE patient_id = ?", userId);
    }

    public long countReports(long userId) {
        return count("SELECT COUNT(*) FROM report WHERE patient_id = ? AND status <> 'deleted'", userId);
    }

    public String passwordHash(long userId) {
        List<String> rows = jdbcTemplate.queryForList(
                "SELECT password_hash FROM sys_user WHERE id = ?", String.class, userId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public long countBlockingConsultations(long userId) {
        return count("""
                SELECT COUNT(*) FROM consultation
                WHERE patient_id = ? AND status IN ('pending', 'processing')
                """, userId);
    }

    public void anonymizeAndDisable(long userId) {
        jdbcTemplate.update("""
                UPDATE sys_user
                SET status = 'deleted', deleted_at = ?, display_name = '已注销用户', phone = NULL, email = NULL
                WHERE id = ?
                """, Timestamp.valueOf(LocalDateTime.now()), userId);
        jdbcTemplate.update("UPDATE patient_profile SET nickname = '已注销用户' WHERE user_id = ?", userId);
    }

    public void revokeSessions(long userId) {
        jdbcTemplate.update("""
                UPDATE sys_user_session SET revoked_at = ?, revoked_reason = 'account_cancelled'
                WHERE user_id = ? AND revoked_at IS NULL
                """, Timestamp.valueOf(LocalDateTime.now()), userId);
    }

    private long count(String sql, long userId) {
        Long total = jdbcTemplate.queryForObject(sql, Long.class, userId);
        return total == null ? 0 : total;
    }

    private String excerpt(String value) {
        if (value == null) {
            return "";
        }
        String oneLine = value.replaceAll("\\s+", " ").trim();
        return oneLine.length() <= 80 ? oneLine : oneLine.substring(0, 80) + "…";
    }
}
