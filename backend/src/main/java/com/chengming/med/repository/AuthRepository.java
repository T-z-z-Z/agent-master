package com.chengming.med.repository;

import com.chengming.med.domain.auth.AccountRow;
import com.chengming.med.domain.auth.SessionRow;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;


@Repository
public class AuthRepository {

    private static final String ACCOUNT_SELECT = """
            SELECT u.id, u.username, u.password_hash, u.role_type, u.display_name, u.phone, u.email, u.status,
                   dp.department_id, d.name AS department_name
            FROM sys_user u
            LEFT JOIN doctor_profile dp ON dp.user_id = u.id
            LEFT JOIN department d ON d.id = dp.department_id
            """;

    private final JdbcTemplate jdbcTemplate;

    public AuthRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public AccountRow findByUsername(String username) {
        List<AccountRow> rows = jdbcTemplate.query(ACCOUNT_SELECT + " WHERE u.username = ?",
                this::mapAccount, username);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public AccountRow findById(long id) {
        List<AccountRow> rows = jdbcTemplate.query(ACCOUNT_SELECT + " WHERE u.id = ?",
                this::mapAccount, id);
        return rows.isEmpty() ? null : rows.get(0);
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

    public Set<String> permissions(long userId) {
        return new HashSet<>(jdbcTemplate.queryForList("""
                SELECT DISTINCT p.code
                FROM sys_permission p
                JOIN sys_role_permission rp ON rp.permission_id = p.id
                JOIN sys_user_role ur ON ur.role_id = rp.role_id
                WHERE ur.user_id = ?
                """, String.class, userId));
    }

    public long createPatient(String username, String passwordHash, String displayName,
                              String phone, String email) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO sys_user (username, password_hash, role_type, display_name, phone, email, status)
                    VALUES (?, ?, 'patient', ?, ?, ?, 'active')
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, username);
            ps.setString(2, passwordHash);
            ps.setString(3, displayName);
            ps.setString(4, phone);
            ps.setString(5, email);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("创建账号失败：未返回主键");
        }
        long userId = key.longValue();
        jdbcTemplate.update("""
                INSERT INTO patient_profile (user_id, nickname, gender) VALUES (?, ?, 'unknown')
                """, userId, displayName);
        jdbcTemplate.update("""
                INSERT INTO sys_user_role (user_id, role_id)
                SELECT ?, id FROM sys_role WHERE code = 'patient'
                """, userId);
        return userId;
    }

    public void createSession(String sessionId, long userId, String tokenHash,
                              LocalDateTime issuedAt, LocalDateTime expiresAt,
                              String ip, String userAgent) {
        jdbcTemplate.update("""
                INSERT INTO sys_user_session
                    (id, user_id, token_hash, issued_at, expires_at, ip, user_agent, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, sessionId, userId, tokenHash,
                Timestamp.valueOf(issuedAt), Timestamp.valueOf(expiresAt), ip, userAgent,
                Timestamp.valueOf(issuedAt));
    }

    public SessionRow findSession(String tokenHash) {
        List<SessionRow> rows = jdbcTemplate.query("""
                SELECT s.id AS session_id, s.user_id, s.expires_at, s.revoked_at,
                       u.id, u.username, u.password_hash, u.role_type, u.display_name,
                       u.phone, u.email, u.status, dp.department_id, d.name AS department_name
                FROM sys_user_session s
                JOIN sys_user u ON u.id = s.user_id
                LEFT JOIN doctor_profile dp ON dp.user_id = u.id
                LEFT JOIN department d ON d.id = dp.department_id
                WHERE s.token_hash = ?
                """, (rs, rowNum) -> new SessionRow(
                rs.getString("session_id"),
                rs.getLong("user_id"),
                rs.getObject("expires_at", LocalDateTime.class),
                rs.getObject("revoked_at", LocalDateTime.class),
                new AccountRow(
                        rs.getLong("id"),
                        rs.getString("username"),
                        rs.getString("password_hash"),
                        rs.getString("role_type"),
                        rs.getString("display_name"),
                        rs.getString("phone"),
                        rs.getString("email"),
                        rs.getString("status"),
                        rs.getObject("department_id", Long.class),
                        rs.getString("department_name")
                )
        ), tokenHash);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void revokeSession(String tokenHash, String reason) {
        jdbcTemplate.update("""
                UPDATE sys_user_session SET revoked_at = ?, revoked_reason = ?
                WHERE token_hash = ? AND revoked_at IS NULL
                """, Timestamp.valueOf(LocalDateTime.now()), reason, tokenHash);
    }

    public void revokeAllSessions(long userId, String reason) {
        jdbcTemplate.update("""
                UPDATE sys_user_session SET revoked_at = ?, revoked_reason = ?
                WHERE user_id = ? AND revoked_at IS NULL
                """, Timestamp.valueOf(LocalDateTime.now()), reason, userId);
    }

    public void updateLastLogin(long userId) {
        jdbcTemplate.update("UPDATE sys_user SET last_login_at = ? WHERE id = ?",
                Timestamp.valueOf(LocalDateTime.now()), userId);
    }

    public void updatePassword(long userId, String passwordHash) {
        jdbcTemplate.update("UPDATE sys_user SET password_hash = ? WHERE id = ?", passwordHash, userId);
    }

    public void updateStatus(long userId, String status) {
        jdbcTemplate.update("UPDATE sys_user SET status = ?, deleted_at = IF(? = 'deleted', ?, deleted_at) WHERE id = ?",
                status, status, status.equals("deleted") ? Timestamp.valueOf(LocalDateTime.now()) : null, userId);
    }

    public String newSessionId() {
        return UUID.randomUUID().toString();
    }

    private AccountRow mapAccount(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new AccountRow(
                rs.getLong("id"),
                rs.getString("username"),
                rs.getString("password_hash"),
                rs.getString("role_type"),
                rs.getString("display_name"),
                rs.getString("phone"),
                rs.getString("email"),
                rs.getString("status"),
                rs.getObject("department_id", Long.class),
                rs.getString("department_name")
        );
    }
}
