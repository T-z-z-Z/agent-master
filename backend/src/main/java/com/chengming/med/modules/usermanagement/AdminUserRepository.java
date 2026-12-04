package com.chengming.med.modules.usermanagement;

import com.chengming.med.modules.usermanagement.dto.AdminUserView;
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
public class AdminUserRepository {

    private static final String SELECT = """
            SELECT u.id, u.username, u.display_name, u.role_type, u.status, u.phone, u.email,
                   u.last_login_at, u.created_at,
                   dp.department_id, d.name AS department_name, dp.title, dp.work_status,
                   (SELECT COUNT(*) FROM consultation c WHERE c.patient_id = u.id) AS consultation_count,
                   (SELECT COUNT(*) FROM medical_record mr WHERE mr.doctor_id = u.id AND mr.status = 'published')
                       AS medical_record_count
            FROM sys_user u
            LEFT JOIN doctor_profile dp ON dp.user_id = u.id
            LEFT JOIN department d ON d.id = dp.department_id
            """;

    private final JdbcTemplate jdbcTemplate;

    public AdminUserRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<AdminUserView> page(String role, String keyword, String status, int page, int pageSize) {
        StringBuilder sql = new StringBuilder(SELECT + " WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        appendFilters(sql, args, role, keyword, status);
        sql.append(" ORDER BY u.created_at DESC LIMIT ? OFFSET ?");
        args.add(pageSize);
        args.add((long) (page - 1) * pageSize);
        return jdbcTemplate.query(sql.toString(), this::map, args.toArray());
    }

    public long count(String role, String keyword, String status) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM sys_user u WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        appendFilters(sql, args, role, keyword, status);
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0 : total;
    }

    private void appendFilters(StringBuilder sql, List<Object> args, String role, String keyword, String status) {
        if (role != null && !role.isBlank() && !"all".equals(role)) {
            sql.append(" AND u.role_type = ?");
            args.add(role);
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (u.username LIKE ? OR u.display_name LIKE ? OR u.phone LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
            args.add(like);
        }
        if (status != null && !status.isBlank() && !"all".equals(status)) {
            sql.append(" AND u.status = ?");
            args.add(status);
        } else {
            sql.append(" AND u.status <> 'deleted'");
        }
    }

    public AdminUserView find(long id) {
        List<AdminUserView> rows = jdbcTemplate.query(SELECT + " WHERE u.id = ?", this::map, id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public long createStaff(String username, String passwordHash, String roleType, String displayName,
                            String phone, String email) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO sys_user (username, password_hash, role_type, display_name, phone, email, status)
                    VALUES (?, ?, ?, ?, ?, ?, 'active')
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, username);
            ps.setString(2, passwordHash);
            ps.setString(3, roleType);
            ps.setString(4, displayName);
            ps.setString(5, phone);
            ps.setString(6, email);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0 : key.longValue();
    }

    public void assignRole(long userId, String roleCode) {
        jdbcTemplate.update("""
                INSERT INTO sys_user_role (user_id, role_id)
                SELECT ?, id FROM sys_role WHERE code = ?
                """, userId, roleCode);
    }

    public void insertDoctorProfile(long userId, long departmentId, String realName, String title,
                                    String introduction) {
        jdbcTemplate.update("""
                INSERT INTO doctor_profile (user_id, department_id, real_name, title, introduction, work_status)
                VALUES (?, ?, ?, ?, ?, 'online')
                """, userId, departmentId, realName, title, introduction);
    }

    public void updateStatus(long userId, String status) {
        jdbcTemplate.update("UPDATE sys_user SET status = ? WHERE id = ?", status, userId);
    }

    public void revokeSessions(long userId, String reason) {
        jdbcTemplate.update("""
                UPDATE sys_user_session SET revoked_at = ?, revoked_reason = ?
                WHERE user_id = ? AND revoked_at IS NULL
                """, Timestamp.valueOf(LocalDateTime.now()), reason, userId);
    }

    public void updatePassword(long userId, String passwordHash) {
        jdbcTemplate.update("UPDATE sys_user SET password_hash = ? WHERE id = ?", passwordHash, userId);
    }

    public void updateDoctorDepartment(long userId, long departmentId) {
        jdbcTemplate.update("UPDATE doctor_profile SET department_id = ? WHERE user_id = ?", departmentId, userId);
    }

    public boolean departmentExists(long departmentId) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM department WHERE id = ? AND status = 'active'", Long.class, departmentId);
        return count != null && count > 0;
    }

    public boolean usernameExists(String username) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_user WHERE username = ?", Long.class, username);
        return count != null && count > 0;
    }

    public boolean phoneExists(String phone) {
        if (phone == null || phone.isBlank()) {
            return false;
        }
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_user WHERE phone = ?", Long.class, phone);
        return count != null && count > 0;
    }

    public long countProcessingByDoctor(long doctorId) {
        Long total = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM consultation WHERE doctor_id = ? AND status = 'processing'
                """, Long.class, doctorId);
        return total == null ? 0 : total;
    }

    public long countActiveConsultations(long patientId) {
        Long total = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM consultation
                WHERE patient_id = ? AND status IN ('draft', 'in_progress', 'pending')
                """, Long.class, patientId);
        return total == null ? 0 : total;
    }

    public void closeActiveConsultations(long patientId, String reason) {
        jdbcTemplate.update("""
                UPDATE consultation
                SET status = 'closed', close_reason = ?, closed_at = ?, version = version + 1, updated_at = ?
                WHERE patient_id = ? AND status IN ('draft', 'in_progress', 'pending')
                """, reason, Timestamp.valueOf(LocalDateTime.now()),
                Timestamp.valueOf(LocalDateTime.now()), patientId);
    }

    private AdminUserView map(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new AdminUserView(
                rs.getLong("id"), rs.getString("username"), rs.getString("display_name"),
                rs.getString("role_type"), rs.getString("status"), rs.getString("phone"),
                rs.getString("email"), rs.getObject("department_id", Long.class),
                rs.getString("department_name"), rs.getString("title"), rs.getString("work_status"),
                rs.getObject("last_login_at", LocalDateTime.class),
                rs.getObject("created_at", LocalDateTime.class),
                rs.getLong("consultation_count"), rs.getLong("medical_record_count"));
    }
}
