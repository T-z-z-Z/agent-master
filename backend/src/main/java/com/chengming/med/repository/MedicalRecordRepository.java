package com.chengming.med.repository;

import com.chengming.med.domain.medicalrecord.MedicalRecordRow;
import com.chengming.med.dto.medicalrecord.RecordHistoryView;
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
public class MedicalRecordRepository {

    private static final String SELECT = """
            SELECT mr.id, mr.consultation_id, mr.patient_id, mr.doctor_id,
                   mr.chief_complaint, mr.present_illness, mr.diagnosis_opinion, mr.medical_advice,
                   mr.status, mr.published_at, mr.version, mr.created_at, mr.updated_at,
                   doc.display_name AS doctor_name, d.name AS department_name
            FROM medical_record mr
            JOIN consultation c ON c.id = mr.consultation_id
            LEFT JOIN department d ON d.id = c.department_id
            JOIN sys_user doc ON doc.id = mr.doctor_id
            """;

    private final JdbcTemplate jdbcTemplate;

    public MedicalRecordRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public MedicalRecordRow findByConsultation(long consultationId) {
        List<MedicalRecordRow> rows = jdbcTemplate.query(
                SELECT + " WHERE mr.consultation_id = ?", this::map, consultationId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public long insert(long consultationId, long patientId, long doctorId, String chiefComplaint,
                       String presentIllness, String diagnosisOpinion, String medicalAdvice,
                       String status, Long modifiedBy) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO medical_record
                        (consultation_id, patient_id, doctor_id, chief_complaint, present_illness,
                         diagnosis_opinion, medical_advice, status, published_at, last_modified_by,
                         version, created_at, updated_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, consultationId);
            ps.setLong(2, patientId);
            ps.setLong(3, doctorId);
            ps.setString(4, chiefComplaint);
            ps.setString(5, presentIllness);
            ps.setString(6, diagnosisOpinion);
            ps.setString(7, medicalAdvice);
            ps.setString(8, status);
            ps.setTimestamp(9, "published".equals(status) ? Timestamp.valueOf(LocalDateTime.now()) : null);
            ps.setObject(10, modifiedBy);
            ps.setTimestamp(11, Timestamp.valueOf(LocalDateTime.now()));
            ps.setTimestamp(12, Timestamp.valueOf(LocalDateTime.now()));
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0 : key.longValue();
    }

    public int update(long id, int version, String chiefComplaint, String presentIllness,
                      String diagnosisOpinion, String medicalAdvice, String status, Long modifiedBy) {
        return jdbcTemplate.update("""
                UPDATE medical_record
                SET chief_complaint = ?, present_illness = ?, diagnosis_opinion = ?, medical_advice = ?,
                    status = ?, published_at = IF(? = 'published', ?, published_at),
                    last_modified_by = ?, version = version + 1, updated_at = ?
                WHERE id = ? AND version = ? AND status = 'draft'
                """, chiefComplaint, presentIllness, diagnosisOpinion, medicalAdvice,
                status, status, Timestamp.valueOf(LocalDateTime.now()), modifiedBy,
                Timestamp.valueOf(LocalDateTime.now()), id, version);
    }

    public void insertHistory(long recordId, Long changedBy, String summary, String beforeJson, String afterJson) {
        jdbcTemplate.update("""
                INSERT INTO medical_record_history
                    (medical_record_id, changed_by, change_summary, before_snapshot, after_snapshot, created_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, recordId, changedBy, summary, beforeJson, afterJson,
                Timestamp.valueOf(LocalDateTime.now()));
    }

    public List<RecordHistoryView> history(long recordId) {
        return jdbcTemplate.query("""
                SELECT h.id, h.changed_by, u.display_name AS changed_by_name, h.change_summary, h.created_at
                FROM medical_record_history h
                LEFT JOIN sys_user u ON u.id = h.changed_by
                WHERE h.medical_record_id = ?
                ORDER BY h.created_at DESC
                """, (rs, rowNum) -> new RecordHistoryView(
                rs.getLong("id"), rs.getObject("changed_by", Long.class), rs.getString("changed_by_name"),
                rs.getString("change_summary"), rs.getObject("created_at", LocalDateTime.class)),
                recordId);
    }

    private MedicalRecordRow map(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new MedicalRecordRow(
                rs.getLong("id"), rs.getLong("consultation_id"), rs.getLong("patient_id"),
                rs.getLong("doctor_id"), rs.getString("chief_complaint"), rs.getString("present_illness"),
                rs.getString("diagnosis_opinion"), rs.getString("medical_advice"), rs.getString("status"),
                rs.getObject("published_at", LocalDateTime.class), rs.getInt("version"),
                rs.getObject("created_at", LocalDateTime.class), rs.getObject("updated_at", LocalDateTime.class),
                rs.getString("doctor_name"), rs.getString("department_name"));
    }
}
