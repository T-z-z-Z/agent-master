package com.chengming.med.modules.personal;

import com.chengming.med.modules.personal.dto.NotificationView;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 站内通知统一投递入口。业务模块通过该服务投递，个人中心只负责展示与已读。
 */
@Service
public class NotificationService {

    private final JdbcTemplate jdbcTemplate;

    public NotificationService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void notifyUser(long userId, String type, String title, String content,
                           String relatedType, Long relatedId) {
        jdbcTemplate.update("""
                INSERT INTO notification
                    (user_id, type, title, content, related_type, related_id, is_read, created_at)
                VALUES (?, ?, ?, ?, ?, ?, 0, ?)
                """, userId, type, title, content, relatedType, relatedId,
                Timestamp.valueOf(LocalDateTime.now()));
    }

    public List<NotificationView> list(long userId, boolean unreadOnly, int page, int pageSize) {
        String sql = """
                SELECT id, type, title, content, related_type, related_id, is_read, created_at
                FROM notification WHERE user_id = ?
                """ + (unreadOnly ? " AND is_read = 0" : "")
                + " ORDER BY created_at DESC LIMIT ? OFFSET ?";
        return jdbcTemplate.query(sql, (rs, rowNum) -> new NotificationView(
                rs.getLong("id"), rs.getString("type"), rs.getString("title"), rs.getString("content"),
                rs.getString("related_type"), rs.getObject("related_id", Long.class),
                rs.getBoolean("is_read"), rs.getObject("created_at", LocalDateTime.class)
        ), userId, pageSize, (long) (page - 1) * pageSize);
    }

    public long count(long userId, boolean unreadOnly) {
        String sql = "SELECT COUNT(*) FROM notification WHERE user_id = ?"
                + (unreadOnly ? " AND is_read = 0" : "");
        Long total = jdbcTemplate.queryForObject(sql, Long.class, userId);
        return total == null ? 0 : total;
    }

    public void markRead(long id, long userId) {
        jdbcTemplate.update("""
                UPDATE notification SET is_read = 1, read_at = ?
                WHERE id = ? AND user_id = ? AND is_read = 0
                """, Timestamp.valueOf(LocalDateTime.now()), id, userId);
    }

    public void markAllRead(long userId) {
        jdbcTemplate.update("""
                UPDATE notification SET is_read = 1, read_at = ?
                WHERE user_id = ? AND is_read = 0
                """, Timestamp.valueOf(LocalDateTime.now()), userId);
    }
}
