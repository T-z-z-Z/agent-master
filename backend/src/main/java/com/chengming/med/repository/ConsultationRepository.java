package com.chengming.med.repository;

import com.chengming.med.domain.consultation.ConsultationRow;
import com.chengming.med.domain.consultation.DepartmentRow;
import com.chengming.med.domain.consultation.MessageRow;
import com.chengming.med.domain.consultation.PatientHealthBasics;
import com.chengming.med.domain.consultation.SymptomRow;
import java.math.BigDecimal;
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
public class ConsultationRepository {

    private static final String SELECT = """
            SELECT c.id, c.consultation_no, c.patient_id, c.department_id, c.suggested_department_id, c.doctor_id,
                   c.status, c.risk_level, c.chief_complaint, c.symptom_summary, c.ai_analysis, c.ai_advice,
                   c.urgency, c.symptom_category, c.close_reason, c.submitted_at, c.accepted_at,
                   c.completed_at, c.closed_at, c.version, c.created_at, c.updated_at,
                   d.name AS department_name, sd.name AS suggested_department_name,
                   doc.display_name AS doctor_name, p.display_name AS patient_name
            FROM consultation c
            LEFT JOIN department d ON d.id = c.department_id
            LEFT JOIN department sd ON sd.id = c.suggested_department_id
            LEFT JOIN sys_user doc ON doc.id = c.doctor_id
            JOIN sys_user p ON p.id = c.patient_id
            """;

    private final JdbcTemplate jdbcTemplate;

    public ConsultationRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public ConsultationRow find(long id) {
        List<ConsultationRow> rows = jdbcTemplate.query(SELECT + " WHERE c.id = ?", this::mapConsultation, id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public ConsultationRow findByNo(String consultationNo) {
        List<ConsultationRow> rows = jdbcTemplate.query(SELECT + " WHERE c.consultation_no = ?",
                this::mapConsultation, consultationNo);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<ConsultationRow> listByPatient(long patientId, String status, int page, int pageSize) {
        StringBuilder sql = new StringBuilder(SELECT + " WHERE c.patient_id = ?");
        List<Object> args = new ArrayList<>();
        args.add(patientId);
        if (status != null && !status.isBlank() && !"all".equals(status)) {
            sql.append(" AND c.status = ?");
            args.add(status);
        }
        sql.append(" ORDER BY c.created_at DESC LIMIT ? OFFSET ?");
        args.add(pageSize);
        args.add((long) (page - 1) * pageSize);
        return jdbcTemplate.query(sql.toString(), this::mapConsultation, args.toArray());
    }

    public long countByPatient(long patientId, String status) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM consultation WHERE patient_id = ?");
        List<Object> args = new ArrayList<>();
        args.add(patientId);
        if (status != null && !status.isBlank() && !"all".equals(status)) {
            sql.append(" AND status = ?");
            args.add(status);
        }
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0 : total;
    }

    public long countTodayByPatient(long patientId) {
        Long total = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM consultation WHERE patient_id = ? AND created_at >= ?
                """, Long.class, patientId, Timestamp.valueOf(LocalDateTime.now().toLocalDate().atStartOfDay()));
        return total == null ? 0 : total;
    }

    public long insertConsultation(String consultationNo, long patientId, String chiefComplaint) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO consultation
                        (consultation_no, patient_id, status, risk_level, chief_complaint, version, created_at, updated_at)
                    VALUES (?, ?, 'draft', 'low', ?, 1, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, consultationNo);
            ps.setLong(2, patientId);
            ps.setString(3, chiefComplaint);
            ps.setTimestamp(4, Timestamp.valueOf(LocalDateTime.now()));
            ps.setTimestamp(5, Timestamp.valueOf(LocalDateTime.now()));
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0 : key.longValue();
    }

    public void insertSymptom(long consultationId, String chiefComplaint, String pastHistory, String allergyHistory) {
        jdbcTemplate.update("""
                INSERT INTO consultation_symptom
                    (consultation_id, chief_complaint, past_history, allergy_history, updated_at)
                VALUES (?, ?, ?, ?, ?)
                """, consultationId, chiefComplaint, pastHistory, allergyHistory, Timestamp.valueOf(LocalDateTime.now()));
    }

    public SymptomRow findSymptom(long consultationId) {
        List<SymptomRow> rows = jdbcTemplate.query("""
                SELECT consultation_id, chief_complaint, duration_text, severity, temperature_c,
                       accompanying_symptoms, past_history, allergy_history, medication_history, symptom_category
                FROM consultation_symptom WHERE consultation_id = ?
                """, (rs, rowNum) -> new SymptomRow(
                rs.getLong("consultation_id"),
                rs.getString("chief_complaint"),
                rs.getString("duration_text"),
                rs.getString("severity"),
                rs.getBigDecimal("temperature_c"),
                rs.getString("accompanying_symptoms"),
                rs.getString("past_history"),
                rs.getString("allergy_history"),
                rs.getString("medication_history"),
                rs.getString("symptom_category"),
                rs.getString("duration_text") != null && !rs.getString("duration_text").isBlank(),
                rs.getString("accompanying_symptoms") != null && !rs.getString("accompanying_symptoms").isBlank(),
                rs.getString("past_history") != null && !rs.getString("past_history").isBlank()
        ), consultationId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void updateSymptom(long consultationId, String durationText, String severity, BigDecimal temperatureC,
                              String accompanyingSymptoms, String pastHistory, String allergyHistory,
                              String medicationHistory, String symptomCategory, String slotStatusJson) {
        jdbcTemplate.update("""
                UPDATE consultation_symptom
                SET duration_text = ?, severity = ?, temperature_c = ?, accompanying_symptoms = ?,
                    past_history = ?, allergy_history = ?, medication_history = ?, symptom_category = ?,
                    slot_status = ?, updated_at = ?
                WHERE consultation_id = ?
                """, durationText, severity, temperatureC, accompanyingSymptoms, pastHistory, allergyHistory,
                medicationHistory, symptomCategory, slotStatusJson,
                Timestamp.valueOf(LocalDateTime.now()), consultationId);
    }

    public long insertMessage(long consultationId, String senderType, Long senderId, String messageType,
                              String content, int sequenceNo) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO consultation_message
                        (consultation_id, sender_type, sender_id, message_type, content, sequence_no, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, consultationId);
            ps.setString(2, senderType);
            ps.setObject(3, senderId);
            ps.setString(4, messageType);
            ps.setString(5, content);
            ps.setInt(6, sequenceNo);
            ps.setTimestamp(7, Timestamp.valueOf(LocalDateTime.now()));
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0 : key.longValue();
    }

    public int nextSequence(long consultationId) {
        Integer next = jdbcTemplate.queryForObject("""
                SELECT COALESCE(MAX(sequence_no), 0) + 1 FROM consultation_message WHERE consultation_id = ?
                """, Integer.class, consultationId);
        return next == null ? 1 : next;
    }

    public int countMessagesBySender(long consultationId, String senderType) {
        Integer count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM consultation_message WHERE consultation_id = ? AND sender_type = ?
                """, Integer.class, consultationId, senderType);
        return count == null ? 0 : count;
    }

    public List<MessageRow> listMessages(long consultationId) {
        return jdbcTemplate.query("""
                SELECT id, sender_type, sender_id, message_type, content, sequence_no, created_at
                FROM consultation_message WHERE consultation_id = ? ORDER BY sequence_no ASC
                """, (rs, rowNum) -> new MessageRow(
                rs.getLong("id"), rs.getString("sender_type"), rs.getObject("sender_id", Long.class),
                rs.getString("message_type"), rs.getString("content"), rs.getInt("sequence_no"),
                rs.getObject("created_at", LocalDateTime.class)
        ), consultationId);
    }

    public void updateAnalysis(long id, String symptomSummary, String aiAnalysis, String aiAdvice,
                               String urgency, String riskLevel, String symptomCategory,
                               Long suggestedDepartmentId, String slotJson) {
        jdbcTemplate.update("""
                UPDATE consultation
                SET symptom_summary = ?, ai_analysis = ?, ai_advice = ?, urgency = ?, risk_level = ?,
                    symptom_category = ?, suggested_department_id = ?, version = version + 1, updated_at = ?
                WHERE id = ? AND status IN ('draft', 'in_progress')
                """, symptomSummary, aiAnalysis, aiAdvice, urgency, riskLevel, symptomCategory,
                suggestedDepartmentId, Timestamp.valueOf(LocalDateTime.now()), id);
        if (slotJson != null) {
            jdbcTemplate.update("""
                    UPDATE consultation_symptom SET symptom_category = ?, slot_status = ?, updated_at = ?
                    WHERE consultation_id = ?
                    """, symptomCategory, slotJson, Timestamp.valueOf(LocalDateTime.now()), id);
        }
    }

    public void updateRisk(long id, String riskLevel, String urgency) {
        jdbcTemplate.update("""
                UPDATE consultation SET risk_level = ?, urgency = ?, version = version + 1, updated_at = ?
                WHERE id = ? AND status IN ('draft', 'in_progress')
                """, riskLevel, urgency, Timestamp.valueOf(LocalDateTime.now()), id);
    }

    public int markInProgress(long id) {
        return jdbcTemplate.update("""
                UPDATE consultation SET status = 'in_progress', updated_at = ? WHERE id = ? AND status = 'draft'
                """, Timestamp.valueOf(LocalDateTime.now()), id);
    }

    public int markSubmitted(long id, int expectedVersion, long departmentId) {
        return jdbcTemplate.update("""
                UPDATE consultation
                SET status = 'pending', department_id = ?, submitted_at = ?, version = version + 1, updated_at = ?
                WHERE id = ? AND status = 'in_progress' AND version = ?
                """, departmentId, Timestamp.valueOf(LocalDateTime.now()),
                Timestamp.valueOf(LocalDateTime.now()), id, expectedVersion);
    }

    public int markClosed(long id, String reason) {
        return jdbcTemplate.update("""
                UPDATE consultation
                SET status = 'closed', close_reason = ?, closed_at = ?, version = version + 1, updated_at = ?
                WHERE id = ? AND status = 'pending'
                """, reason, Timestamp.valueOf(LocalDateTime.now()),
                Timestamp.valueOf(LocalDateTime.now()), id);
    }

    public int markClosedByPatientDisable(long patientId, String reason) {
        return jdbcTemplate.update("""
                UPDATE consultation
                SET status = 'closed', close_reason = ?, closed_at = ?, version = version + 1, updated_at = ?
                WHERE patient_id = ? AND status IN ('draft', 'in_progress', 'pending')
                """, reason, Timestamp.valueOf(LocalDateTime.now()),
                Timestamp.valueOf(LocalDateTime.now()), patientId);
    }

    public int markCompleted(long id, long doctorId) {
        return jdbcTemplate.update("""
                UPDATE consultation
                SET status = 'completed', completed_at = ?, version = version + 1, updated_at = ?
                WHERE id = ? AND status = 'processing' AND doctor_id = ?
                """, Timestamp.valueOf(LocalDateTime.now()), Timestamp.valueOf(LocalDateTime.now()), id, doctorId);
    }

    public void insertStatusLog(long consultationId, String fromStatus, String toStatus,
                                Long operatorId, String operatorName, String reason) {
        jdbcTemplate.update("""
                INSERT INTO consultation_status_log
                    (consultation_id, from_status, to_status, operator_id, operator_name, reason, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, consultationId, fromStatus, toStatus, operatorId, operatorName, reason,
                Timestamp.valueOf(LocalDateTime.now()));
    }

    public DepartmentRow findDepartmentByCode(String code) {
        List<DepartmentRow> rows = jdbcTemplate.query("""
                SELECT id, code, name FROM department WHERE code = ? AND status = 'active'
                """, (rs, rowNum) -> new DepartmentRow(rs.getLong("id"), rs.getString("code"), rs.getString("name")), code);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public DepartmentRow findActiveDepartment(long id) {
        List<DepartmentRow> rows = jdbcTemplate.query("""
                SELECT id, code, name FROM department WHERE id = ? AND status = 'active'
                """, (rs, rowNum) -> new DepartmentRow(rs.getLong("id"), rs.getString("code"), rs.getString("name")), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public PatientHealthBasics findPatientHealthBasics(long patientId) {
        List<PatientHealthBasics> rows = jdbcTemplate.query("""
                SELECT past_medical_history, allergy_history FROM patient_profile WHERE user_id = ?
                """, (rs, rowNum) -> new PatientHealthBasics(
                rs.getString("past_medical_history"), rs.getString("allergy_history")), patientId);
        return rows.isEmpty() ? new PatientHealthBasics(null, null) : rows.get(0);
    }

    private ConsultationRow mapConsultation(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new ConsultationRow(
                rs.getLong("id"), rs.getString("consultation_no"), rs.getLong("patient_id"),
                rs.getObject("department_id", Long.class), rs.getObject("suggested_department_id", Long.class),
                rs.getObject("doctor_id", Long.class), rs.getString("status"), rs.getString("risk_level"),
                rs.getString("chief_complaint"), rs.getString("symptom_summary"),
                rs.getString("ai_analysis"), rs.getString("ai_advice"), rs.getString("urgency"),
                rs.getString("symptom_category"), rs.getString("close_reason"),
                rs.getObject("submitted_at", LocalDateTime.class),
                rs.getObject("accepted_at", LocalDateTime.class),
                rs.getObject("completed_at", LocalDateTime.class),
                rs.getObject("closed_at", LocalDateTime.class),
                rs.getInt("version"),
                rs.getObject("created_at", LocalDateTime.class),
                rs.getObject("updated_at", LocalDateTime.class),
                rs.getString("department_name"), rs.getString("suggested_department_name"),
                rs.getString("doctor_name"), rs.getString("patient_name")
        );
    }
}
