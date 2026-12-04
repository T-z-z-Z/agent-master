package com.chengming.med.modules.healtharchive;

import com.chengming.med.modules.healtharchive.dto.HealthRecordView;
import com.chengming.med.modules.healtharchive.dto.MedicalRecordView;
import com.chengming.med.modules.healtharchive.dto.ReportView;
import com.chengming.med.modules.healtharchive.dto.TrendPoint;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Repository
public class HealthArchiveRepository {

    private final JdbcTemplate jdbcTemplate;

    public HealthArchiveRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long insertRecord(long patientId, String metricType, BigDecimal value, BigDecimal secondary,
                             String unit, LocalDateTime measuredAt, boolean abnormal, String note) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO health_record
                        (patient_id, metric_type, value_numeric, value_secondary, unit, measured_at,
                         is_abnormal, note, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, patientId);
            ps.setString(2, metricType);
            ps.setBigDecimal(3, value);
            ps.setBigDecimal(4, secondary);
            ps.setString(5, unit);
            ps.setTimestamp(6, Timestamp.valueOf(measuredAt));
            ps.setBoolean(7, abnormal);
            ps.setString(8, note);
            ps.setTimestamp(9, Timestamp.valueOf(LocalDateTime.now()));
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0 : key.longValue();
    }

    public List<HealthRecordView> listRecords(long patientId, String metricType, int page, int pageSize) {
        StringBuilder sql = new StringBuilder("""
                SELECT id, metric_type, value_numeric, value_secondary, unit, measured_at, is_abnormal, note
                FROM health_record WHERE patient_id = ?
                """);
        List<Object> args = new ArrayList<>();
        args.add(patientId);
        if (metricType != null && !metricType.isBlank() && !"all".equals(metricType)) {
            sql.append(" AND metric_type = ?");
            args.add(metricType);
        }
        sql.append(" ORDER BY measured_at DESC LIMIT ? OFFSET ?");
        args.add(pageSize);
        args.add((long) (page - 1) * pageSize);
        return jdbcTemplate.query(sql.toString(), this::mapRecord, args.toArray());
    }

    public long countRecords(long patientId, String metricType) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM health_record WHERE patient_id = ?");
        List<Object> args = new ArrayList<>();
        args.add(patientId);
        if (metricType != null && !metricType.isBlank() && !"all".equals(metricType)) {
            sql.append(" AND metric_type = ?");
            args.add(metricType);
        }
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0 : total;
    }

    public List<TrendPoint> trends(long patientId, String metricType, int days) {
        return jdbcTemplate.query("""
                SELECT measured_at, value_numeric, value_secondary, is_abnormal
                FROM health_record
                WHERE patient_id = ? AND metric_type = ? AND measured_at >= ?
                ORDER BY measured_at ASC
                """, (rs, rowNum) -> new TrendPoint(
                rs.getObject("measured_at", LocalDateTime.class),
                rs.getBigDecimal("value_numeric"),
                rs.getBigDecimal("value_secondary"),
                rs.getBoolean("is_abnormal")
        ), patientId, metricType, Timestamp.valueOf(LocalDateTime.now().minusDays(days)));
    }

    public void deleteRecord(long id, long patientId) {
        jdbcTemplate.update("DELETE FROM health_record WHERE id = ? AND patient_id = ?", id, patientId);
    }

    public List<ReportView> listReports(long patientId) {
        return jdbcTemplate.query("""
                SELECT r.id, r.report_type, r.hospital, r.report_date, r.interpretation,
                       r.interpreted_at, r.status, f.original_name, f.mime_type, f.file_size
                FROM report r
                JOIN file_asset f ON f.id = r.file_id
                WHERE r.patient_id = ? AND r.status <> 'deleted'
                ORDER BY r.report_date DESC, r.id DESC
                """, this::mapReport, patientId);
    }

    public ReportView findReport(long id, long patientId) {
        List<ReportView> rows = jdbcTemplate.query("""
                SELECT r.id, r.report_type, r.hospital, r.report_date, r.interpretation,
                       r.interpreted_at, r.status, f.original_name, f.mime_type, f.file_size
                FROM report r
                JOIN file_asset f ON f.id = r.file_id
                WHERE r.id = ? AND r.patient_id = ? AND r.status <> 'deleted'
                """, this::mapReport, id, patientId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<MedicalRecordView> listMedicalRecords(long patientId) {
        return jdbcTemplate.query("""
                SELECT mr.id, mr.consultation_id, doc.display_name AS doctor_name, d.name AS department_name,
                       mr.chief_complaint, mr.present_illness, mr.diagnosis_opinion, mr.medical_advice,
                       mr.published_at
                FROM medical_record mr
                JOIN consultation c ON c.id = mr.consultation_id
                LEFT JOIN department d ON d.id = c.department_id
                JOIN sys_user doc ON doc.id = mr.doctor_id
                WHERE mr.patient_id = ? AND mr.status = 'published'
                ORDER BY mr.published_at DESC
                """, this::mapMedicalRecord, patientId);
    }

    public MedicalRecordView findMedicalRecord(long id, long patientId) {
        List<MedicalRecordView> rows = jdbcTemplate.query("""
                SELECT mr.id, mr.consultation_id, doc.display_name AS doctor_name, d.name AS department_name,
                       mr.chief_complaint, mr.present_illness, mr.diagnosis_opinion, mr.medical_advice,
                       mr.published_at
                FROM medical_record mr
                JOIN consultation c ON c.id = mr.consultation_id
                LEFT JOIN department d ON d.id = c.department_id
                JOIN sys_user doc ON doc.id = mr.doctor_id
                WHERE mr.id = ? AND mr.patient_id = ? AND mr.status = 'published'
                """, this::mapMedicalRecord, id, patientId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private HealthRecordView mapRecord(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new HealthRecordView(
                rs.getLong("id"), rs.getString("metric_type"), rs.getBigDecimal("value_numeric"),
                rs.getBigDecimal("value_secondary"), rs.getString("unit"),
                rs.getObject("measured_at", LocalDateTime.class), rs.getBoolean("is_abnormal"),
                rs.getString("note"));
    }

    private ReportView mapReport(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new ReportView(
                rs.getLong("id"), rs.getString("report_type"), rs.getString("hospital"),
                rs.getObject("report_date", java.time.LocalDate.class), rs.getString("interpretation"),
                rs.getObject("interpreted_at", LocalDateTime.class), rs.getString("status"),
                rs.getString("original_name"), rs.getString("mime_type"), rs.getLong("file_size"));
    }

    private MedicalRecordView mapMedicalRecord(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new MedicalRecordView(
                rs.getLong("id"), rs.getLong("consultation_id"), rs.getString("doctor_name"),
                rs.getString("department_name"), rs.getString("chief_complaint"),
                rs.getString("present_illness"), rs.getString("diagnosis_opinion"),
                rs.getString("medical_advice"), rs.getObject("published_at", LocalDateTime.class));
    }
}
