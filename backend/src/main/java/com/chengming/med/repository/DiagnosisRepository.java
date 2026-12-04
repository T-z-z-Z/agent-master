package com.chengming.med.repository;

import com.chengming.med.domain.diagnosis.SimilarCaseRow;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;


@Repository
public class DiagnosisRepository {

    private final JdbcTemplate jdbcTemplate;

    public DiagnosisRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<SimilarCaseRow> storedSnapshots(long consultationId) {
        return jdbcTemplate.query("""
                SELECT cl.id, cl.case_no, cl.patient_age, cl.patient_gender, cl.chief_complaint,
                       cl.key_symptoms, cl.diagnosis, scs.similarity_score, scs.rank_no
                FROM consultation_similar_case scs
                JOIN case_library cl ON cl.id = scs.case_id
                WHERE scs.consultation_id = ?
                ORDER BY scs.rank_no ASC
                """, this::mapCase, consultationId);
    }

    public List<SimilarCaseRow> searchCases(long departmentId, String queryText, int limit) {
        try {
            return jdbcTemplate.query("""
                    SELECT cl.id, cl.case_no, cl.patient_age, cl.patient_gender, cl.chief_complaint,
                           cl.key_symptoms, cl.diagnosis,
                           ROUND(LEAST(95, GREATEST(60,
                               MATCH(cl.chief_complaint, cl.key_symptoms, cl.diagnosis)
                               AGAINST (? IN NATURAL LANGUAGE MODE) * 20)), 2) AS similarity_score
                    FROM case_library cl
                    WHERE cl.status = 'active' AND cl.department_id = ?
                      AND MATCH(cl.chief_complaint, cl.key_symptoms, cl.diagnosis)
                          AGAINST (? IN NATURAL LANGUAGE MODE)
                    ORDER BY similarity_score DESC
                    LIMIT ?
                    """, (rs, rowNum) -> mapCase(rs, rowNum, rowNum + 1),
                    queryText, departmentId, queryText, limit);
        } catch (DataAccessException ex) {
            return jdbcTemplate.query("""
                    SELECT cl.id, cl.case_no, cl.patient_age, cl.patient_gender, cl.chief_complaint,
                           cl.key_symptoms, cl.diagnosis, 60.00 AS similarity_score
                    FROM case_library cl
                    WHERE cl.status = 'active' AND cl.department_id = ?
                    ORDER BY cl.id ASC LIMIT ?
                    """, (rs, rowNum) -> mapCase(rs, rowNum, rowNum + 1), departmentId, limit);
        }
    }

    public void saveSnapshot(long consultationId, long caseId, BigDecimal score, int rank) {
        jdbcTemplate.update("""
                INSERT INTO consultation_similar_case (consultation_id, case_id, similarity_score, rank_no, created_at)
                VALUES (?, ?, ?, ?, NOW(3))
                ON DUPLICATE KEY UPDATE similarity_score = VALUES(similarity_score), rank_no = VALUES(rank_no)
                """, consultationId, caseId, score, rank);
    }

    private SimilarCaseRow mapCase(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new SimilarCaseRow(
                rs.getLong("id"), rs.getString("case_no"), rs.getInt("patient_age"),
                rs.getString("patient_gender"), rs.getString("chief_complaint"),
                rs.getString("key_symptoms"), rs.getString("diagnosis"),
                rs.getBigDecimal("similarity_score"), rs.getInt("rank_no"));
    }

    private SimilarCaseRow mapCase(java.sql.ResultSet rs, int rowNum, int rank) throws java.sql.SQLException {
        return new SimilarCaseRow(
                rs.getLong("id"), rs.getString("case_no"), rs.getInt("patient_age"),
                rs.getString("patient_gender"), rs.getString("chief_complaint"),
                rs.getString("key_symptoms"), rs.getString("diagnosis"),
                rs.getBigDecimal("similarity_score"), rank);
    }
}
