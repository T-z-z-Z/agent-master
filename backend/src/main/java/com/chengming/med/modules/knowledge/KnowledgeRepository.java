package com.chengming.med.modules.knowledge;

import com.chengming.med.common.util.JsonUtil;
import com.chengming.med.modules.knowledge.dto.CategoryView;
import com.chengming.med.modules.knowledge.dto.KnowledgeDetail;
import com.chengming.med.modules.knowledge.dto.KnowledgeSummary;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Repository
public class KnowledgeRepository {

    private static final String SUMMARY_COLUMNS = """
            SELECT k.id, k.title, k.category_id, c.name AS category_name, k.summary, k.status,
                   k.source, k.published_at, k.updated_at
            FROM knowledge_item k
            JOIN knowledge_category c ON c.id = k.category_id
            """;

    private static final String DETAIL_COLUMNS = """
            SELECT k.id, k.title, k.category_id, c.name AS category_name, k.summary, k.content,
                   k.keywords, k.source, k.status, k.review_reason, k.uploaded_by, u.display_name AS uploader_name,
                   k.reviewed_by, r.display_name AS reviewer_name, k.published_at, k.created_at, k.updated_at
            FROM knowledge_item k
            JOIN knowledge_category c ON c.id = k.category_id
            LEFT JOIN sys_user u ON u.id = k.uploaded_by
            LEFT JOIN sys_user r ON r.id = k.reviewed_by
            """;

    private final JdbcTemplate jdbcTemplate;

    public KnowledgeRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<KnowledgeSummary> searchPublished(String keyword, Long categoryId, int limit) {
        StringBuilder sql = new StringBuilder("""
                SELECT k.id, k.title, k.category_id, c.name AS category_name, k.summary, k.status,
                       k.source, k.published_at, k.updated_at,
                       MATCH(k.title, k.summary, k.content) AGAINST (? IN NATURAL LANGUAGE MODE) AS score
                FROM knowledge_item k
                JOIN knowledge_category c ON c.id = k.category_id
                WHERE k.status = 'published'
                """);
        List<Object> args = new ArrayList<>();
        args.add(keyword);
        if (categoryId != null) {
            sql.append(" AND k.category_id = ?");
            args.add(categoryId);
        }
        sql.append(" AND MATCH(k.title, k.summary, k.content) AGAINST (? IN NATURAL LANGUAGE MODE)");
        args.add(keyword);
        sql.append(" ORDER BY score DESC, k.published_at DESC LIMIT ?");
        args.add(limit);
        try {
            return jdbcTemplate.query(sql.toString(), this::mapSummaryWithScore, args.toArray());
        } catch (DataAccessException ex) {
            return searchPublishedFallback(keyword, categoryId, limit);
        }
    }

    public List<KnowledgeSummary> recentPublished(Long categoryId, int limit) {
        StringBuilder sql = new StringBuilder(SUMMARY_COLUMNS + " WHERE k.status = 'published'");
        List<Object> args = new ArrayList<>();
        if (categoryId != null) {
            sql.append(" AND k.category_id = ?");
            args.add(categoryId);
        }
        sql.append(" ORDER BY k.published_at DESC LIMIT ?");
        args.add(limit);
        return jdbcTemplate.query(sql.toString(), this::mapSummary, args.toArray());
    }

    private List<KnowledgeSummary> searchPublishedFallback(String keyword, Long categoryId, int limit) {
        StringBuilder sql = new StringBuilder(SUMMARY_COLUMNS + """
                 WHERE k.status = 'published'
                   AND (k.title LIKE ? OR k.summary LIKE ? OR k.content LIKE ?)
                """);
        String like = "%" + keyword + "%";
        List<Object> args = new ArrayList<>(List.of(like, like, like));
        if (categoryId != null) {
            sql.append(" AND k.category_id = ?");
            args.add(categoryId);
        }
        sql.append(" ORDER BY k.published_at DESC LIMIT ?");
        args.add(limit);
        return jdbcTemplate.query(sql.toString(), this::mapSummary, args.toArray());
    }

    public KnowledgeDetail findPublished(long id) {
        List<KnowledgeDetail> rows = jdbcTemplate.query(DETAIL_COLUMNS + " WHERE k.id = ? AND k.status = 'published'",
                this::mapDetail, id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public KnowledgeDetail findAny(long id) {
        List<KnowledgeDetail> rows = jdbcTemplate.query(DETAIL_COLUMNS + " WHERE k.id = ?", this::mapDetail, id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<KnowledgeSummary> adminPage(String keyword, String status, Long categoryId, int page, int pageSize) {
        StringBuilder sql = new StringBuilder(SUMMARY_COLUMNS + " WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        appendAdminFilters(sql, args, keyword, status, categoryId);
        sql.append(" ORDER BY k.updated_at DESC LIMIT ? OFFSET ?");
        args.add(pageSize);
        args.add((long) (page - 1) * pageSize);
        return jdbcTemplate.query(sql.toString(), this::mapSummary, args.toArray());
    }

    public long adminCount(String keyword, String status, Long categoryId) {
        StringBuilder sql = new StringBuilder("""
                SELECT COUNT(*) FROM knowledge_item k
                JOIN knowledge_category c ON c.id = k.category_id
                WHERE 1 = 1
                """);
        List<Object> args = new ArrayList<>();
        appendAdminFilters(sql, args, keyword, status, categoryId);
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0 : total;
    }

    private void appendAdminFilters(StringBuilder sql, List<Object> args, String keyword, String status, Long categoryId) {
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (k.title LIKE ? OR k.summary LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
        }
        if (status != null && !status.isBlank() && !"all".equals(status)) {
            sql.append(" AND k.status = ?");
            args.add(status);
        } else {
            sql.append(" AND k.status <> 'deleted'");
        }
        if (categoryId != null) {
            sql.append(" AND k.category_id = ?");
            args.add(categoryId);
        }
    }

    public long insert(String title, long categoryId, String summary, String content,
                       List<String> keywords, String source, Long uploadedBy) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO knowledge_item
                        (title, category_id, summary, content, keywords, source, status, uploaded_by, created_at, updated_at)
                    VALUES (?, ?, ?, ?, ?, ?, 'pending', ?, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, title);
            ps.setLong(2, categoryId);
            ps.setString(3, summary);
            ps.setString(4, content);
            ps.setString(5, JsonUtil.write(keywords == null ? List.of() : keywords));
            ps.setString(6, source);
            ps.setObject(7, uploadedBy);
            ps.setTimestamp(8, Timestamp.valueOf(LocalDateTime.now()));
            ps.setTimestamp(9, Timestamp.valueOf(LocalDateTime.now()));
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0 : key.longValue();
    }

    public void updateContent(long id, String title, long categoryId, String summary, String content,
                              List<String> keywords, String source) {
        jdbcTemplate.update("""
                UPDATE knowledge_item
                SET title = ?, category_id = ?, summary = ?, content = ?, keywords = ?, source = ?,
                    status = 'pending', reviewed_by = NULL, review_reason = NULL, published_at = NULL,
                    updated_at = ?
                WHERE id = ? AND status <> 'deleted'
                """, title, categoryId, summary, content,
                JsonUtil.write(keywords == null ? List.of() : keywords), source,
                Timestamp.valueOf(LocalDateTime.now()), id);
    }

    public void updateStatus(long id, String status, Long reviewerId, String reason, LocalDateTime publishedAt) {
        jdbcTemplate.update("""
                UPDATE knowledge_item
                SET status = ?, reviewed_by = ?, review_reason = ?, published_at = ?, updated_at = ?
                WHERE id = ?
                """, status, reviewerId, reason,
                publishedAt == null ? null : Timestamp.valueOf(publishedAt),
                Timestamp.valueOf(LocalDateTime.now()), id);
    }

    public void softDelete(long id) {
        jdbcTemplate.update("""
                UPDATE knowledge_item SET status = 'deleted', deleted_at = ?, updated_at = ? WHERE id = ?
                """, Timestamp.valueOf(LocalDateTime.now()), Timestamp.valueOf(LocalDateTime.now()), id);
    }

    public List<CategoryView> categories(boolean activeOnly) {
        String sql = "SELECT id, name, sort_order, status FROM knowledge_category"
                + (activeOnly ? " WHERE status = 'active'" : "") + " ORDER BY sort_order, id";
        return jdbcTemplate.query(sql, (rs, rowNum) -> new CategoryView(
                rs.getLong("id"), rs.getString("name"), rs.getInt("sort_order"), rs.getString("status")));
    }

    public boolean categoryNameExists(String name, Long excludeId) {
        Long count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM knowledge_category WHERE name = ? AND (? IS NULL OR id <> ?)
                """, Long.class, name, excludeId, excludeId);
        return count != null && count > 0;
    }

    public long insertCategory(String name, int sortOrder) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO knowledge_category (name, sort_order, status) VALUES (?, ?, 'active')
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, name);
            ps.setInt(2, sortOrder);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0 : key.longValue();
    }

    public void updateCategory(long id, String name, int sortOrder, String status) {
        jdbcTemplate.update("UPDATE knowledge_category SET name = ?, sort_order = ?, status = ? WHERE id = ?",
                name, sortOrder, status, id);
    }

    public void deleteCategory(long id) {
        jdbcTemplate.update("DELETE FROM knowledge_category WHERE id = ?", id);
    }

    public boolean activeCategoryExists(long id) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM knowledge_category WHERE id = ? AND status = 'active'", Long.class, id);
        return count != null && count > 0;
    }

    public long categoryItemCount(long id) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM knowledge_item WHERE category_id = ?", Long.class, id);
        return count == null ? 0 : count;
    }

    private KnowledgeSummary mapSummary(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new KnowledgeSummary(
                rs.getLong("id"), rs.getString("title"), rs.getLong("category_id"),
                rs.getString("category_name"), rs.getString("summary"), rs.getString("status"),
                rs.getString("source"),
                rs.getObject("published_at", LocalDateTime.class),
                rs.getObject("updated_at", LocalDateTime.class), 0);
    }

    private KnowledgeSummary mapSummaryWithScore(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        KnowledgeSummary base = mapSummary(rs, rowNum);
        return new KnowledgeSummary(base.id(), base.title(), base.categoryId(), base.categoryName(),
                base.summary(), base.status(), base.source(), base.publishedAt(), base.updatedAt(),
                rs.getDouble("score"));
    }

    private KnowledgeDetail mapDetail(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new KnowledgeDetail(
                rs.getLong("id"), rs.getString("title"), rs.getLong("category_id"),
                rs.getString("category_name"), rs.getString("summary"), rs.getString("content"),
                JsonUtil.readStringList(rs.getString("keywords")), rs.getString("source"),
                rs.getString("status"), rs.getString("review_reason"),
                rs.getObject("uploaded_by", Long.class), rs.getString("uploader_name"),
                rs.getObject("reviewed_by", Long.class), rs.getString("reviewer_name"),
                rs.getObject("published_at", LocalDateTime.class),
                rs.getObject("created_at", LocalDateTime.class),
                rs.getObject("updated_at", LocalDateTime.class));
    }
}
