package com.chengming.med.repository;

import com.chengming.med.domain.healthconsult.ReportBrief;
import com.chengming.med.dto.healthconsult.HealthConsultView;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;


@Repository
public class HealthConsultationRepository {

    private final JdbcTemplate jdbcTemplate;

    public HealthConsultationRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long insert(long patientId, String type, String question, String answer, String sourceType,
                       Long knowledgeId, Long reportId, Long modelCallId) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO health_consultation
                        (patient_id, consultation_type, question, answer, source_type, knowledge_id,
                         report_id, model_call_id, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, patientId);
            ps.setString(2, type);
            ps.setString(3, question);
            ps.setString(4, answer);
            ps.setString(5, sourceType);
            ps.setObject(6, knowledgeId);
            ps.setObject(7, reportId);
            ps.setObject(8, modelCallId);
            ps.setTimestamp(9, Timestamp.valueOf(LocalDateTime.now()));
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0 : key.longValue();
    }

    public HealthConsultView find(long id) {
        List<HealthConsultView> rows = jdbcTemplate.query("""
                SELECT id, consultation_type, question, answer, source_type, knowledge_id, report_id, created_at
                FROM health_consultation WHERE id = ?
                """, this::map, id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public HealthConsultView findOwned(long id, long patientId) {
        List<HealthConsultView> rows = jdbcTemplate.query("""
                SELECT id, consultation_type, question, answer, source_type, knowledge_id, report_id, created_at
                FROM health_consultation WHERE id = ? AND patient_id = ?
                """, this::map, id, patientId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<HealthConsultView> listByPatient(long patientId, int page, int pageSize) {
        return jdbcTemplate.query("""
                SELECT id, consultation_type, question, answer, source_type, knowledge_id, report_id, created_at
                FROM health_consultation WHERE patient_id = ?
                ORDER BY created_at DESC LIMIT ? OFFSET ?
                """, this::map, patientId, pageSize, (long) (page - 1) * pageSize);
    }

    public long countByPatient(long patientId) {
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM health_consultation WHERE patient_id = ?", Long.class, patientId);
        return total == null ? 0 : total;
    }

    public ReportBrief findReport(long reportId) {
        List<ReportBrief> rows = jdbcTemplate.query("""
                SELECT id, patient_id, report_type, hospital, interpretation
                FROM report WHERE id = ? AND status <> 'deleted'
                """, (rs, rowNum) -> new ReportBrief(
                rs.getLong("id"), rs.getLong("patient_id"), rs.getString("report_type"),
                rs.getString("hospital"), rs.getString("interpretation")), reportId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void saveReportInterpretation(long reportId, long interpretedBy, String interpretation) {
        jdbcTemplate.update("""
                UPDATE report SET interpretation = ?, interpreted_at = ?, interpreted_by = ?,
                    status = 'interpreted', updated_at = ?
                WHERE id = ? AND status <> 'deleted'
                """, interpretation, Timestamp.valueOf(LocalDateTime.now()), interpretedBy,
                Timestamp.valueOf(LocalDateTime.now()), reportId);
    }

    private HealthConsultView map(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new HealthConsultView(
                rs.getLong("id"), rs.getString("consultation_type"), rs.getString("question"),
                rs.getString("answer"), rs.getString("source_type"),
                rs.getObject("knowledge_id", Long.class), rs.getObject("report_id", Long.class),
                rs.getObject("created_at", LocalDateTime.class), false, null);
    }
}
