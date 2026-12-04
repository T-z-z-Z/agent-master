package com.chengming.med.modules.workbench;

import com.chengming.med.modules.workbench.dto.WorkQueueItem;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Repository
public class WorkbenchRepository {

    private final JdbcTemplate jdbcTemplate;

    public WorkbenchRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long countPending(long departmentId) {
        return count("""
                SELECT COUNT(*) FROM consultation WHERE status = 'pending' AND department_id = ?
                """, departmentId);
    }

    public long countHighRiskPending(long departmentId) {
        return count("""
                SELECT COUNT(*) FROM consultation
                WHERE status = 'pending' AND department_id = ? AND risk_level = 'high'
                """, departmentId);
    }

    public long countProcessing(long doctorId) {
        return count("SELECT COUNT(*) FROM consultation WHERE status = 'processing' AND doctor_id = ?", doctorId);
    }

    public long countTodayCompleted(long doctorId) {
        Long total = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM consultation
                WHERE status = 'completed' AND doctor_id = ? AND completed_at >= ?
                """, Long.class, doctorId, Timestamp.valueOf(LocalDate.now().atStartOfDay()));
        return total == null ? 0 : total;
    }

    public long countTodayAccepted(long doctorId) {
        Long total = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM consultation
                WHERE doctor_id = ? AND accepted_at >= ?
                """, Long.class, doctorId, Timestamp.valueOf(LocalDate.now().atStartOfDay()));
        return total == null ? 0 : total;
    }

    public List<WorkQueueItem> pending(long departmentId, String risk, int page, int pageSize) {
        StringBuilder sql = new StringBuilder("""
                SELECT c.id, c.consultation_no, c.patient_id, p.display_name AS patient_name,
                       pp.gender AS patient_gender,
                       TIMESTAMPDIFF(YEAR, pp.birth_date, CURDATE()) AS patient_age,
                       c.chief_complaint, c.risk_level, c.urgency, c.symptom_category, c.status,
                       c.submitted_at, c.accepted_at
                FROM consultation c
                JOIN sys_user p ON p.id = c.patient_id
                LEFT JOIN patient_profile pp ON pp.user_id = c.patient_id
                WHERE c.status = 'pending' AND c.department_id = ?
                """);
        List<Object> args = new ArrayList<>();
        args.add(departmentId);
        if (risk != null && !risk.isBlank() && !"all".equals(risk)) {
            sql.append(" AND c.risk_level = ?");
            args.add(risk);
        }
        sql.append("""
                 ORDER BY CASE c.risk_level WHEN 'high' THEN 0 WHEN 'medium' THEN 1 ELSE 2 END,
                          c.submitted_at ASC
                 LIMIT ? OFFSET ?
                """);
        args.add(pageSize);
        args.add((long) (page - 1) * pageSize);
        return jdbcTemplate.query(sql.toString(), this::mapItem, args.toArray());
    }

    public long countPendingFiltered(long departmentId, String risk) {
        StringBuilder sql = new StringBuilder("""
                SELECT COUNT(*) FROM consultation WHERE status = 'pending' AND department_id = ?
                """);
        List<Object> args = new ArrayList<>();
        args.add(departmentId);
        if (risk != null && !risk.isBlank() && !"all".equals(risk)) {
            sql.append(" AND risk_level = ?");
            args.add(risk);
        }
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0 : total;
    }

    public List<WorkQueueItem> processing(long doctorId) {
        return jdbcTemplate.query("""
                SELECT c.id, c.consultation_no, c.patient_id, p.display_name AS patient_name,
                       pp.gender AS patient_gender,
                       TIMESTAMPDIFF(YEAR, pp.birth_date, CURDATE()) AS patient_age,
                       c.chief_complaint, c.risk_level, c.urgency, c.symptom_category, c.status,
                       c.submitted_at, c.accepted_at
                FROM consultation c
                JOIN sys_user p ON p.id = c.patient_id
                LEFT JOIN patient_profile pp ON pp.user_id = c.patient_id
                WHERE c.status = 'processing' AND c.doctor_id = ?
                ORDER BY c.accepted_at ASC
                """, this::mapItem, doctorId);
    }

    public int accept(long id, long doctorId, long departmentId) {
        return jdbcTemplate.update("""
                UPDATE consultation
                SET status = 'processing', doctor_id = ?, accepted_at = ?, version = version + 1, updated_at = ?
                WHERE id = ? AND status = 'pending' AND department_id = ?
                """, doctorId, Timestamp.valueOf(LocalDateTime.now()),
                Timestamp.valueOf(LocalDateTime.now()), id, departmentId);
    }

    public boolean isOnline(long doctorId) {
        List<String> rows = jdbcTemplate.queryForList(
                "SELECT work_status FROM doctor_profile WHERE user_id = ?", String.class, doctorId);
        return !rows.isEmpty() && "online".equals(rows.get(0));
    }

    public Integer patientAge(long patientId) {
        return jdbcTemplate.queryForObject("""
                SELECT TIMESTAMPDIFF(YEAR, birth_date, CURDATE()) FROM patient_profile WHERE user_id = ?
                """, Integer.class, patientId);
    }

    private long count(String sql, Object... args) {
        Long total = jdbcTemplate.queryForObject(sql, Long.class, args);
        return total == null ? 0 : total;
    }

    private WorkQueueItem mapItem(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        Integer age = rs.getObject("patient_age", Integer.class);
        return new WorkQueueItem(
                rs.getLong("id"), rs.getString("consultation_no"), rs.getLong("patient_id"),
                rs.getString("patient_name"), age, rs.getString("patient_gender"),
                rs.getString("chief_complaint"), rs.getString("risk_level"), rs.getString("urgency"),
                rs.getString("symptom_category"), rs.getString("status"),
                rs.getObject("submitted_at", LocalDateTime.class),
                rs.getObject("accepted_at", LocalDateTime.class));
    }
}
