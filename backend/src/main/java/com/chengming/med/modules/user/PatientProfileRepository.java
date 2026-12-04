package com.chengming.med.modules.user;

import com.chengming.med.modules.user.dto.PatientProfileView;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;

@Repository
public class PatientProfileRepository {

    private final JdbcTemplate jdbcTemplate;

    public PatientProfileRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public PatientProfileView find(long userId) {
        List<PatientProfileView> rows = jdbcTemplate.query("""
                SELECT u.id, u.username, u.display_name, u.phone, u.email,
                       p.nickname, p.gender, p.birth_date, p.height_cm, p.weight_kg,
                       p.allergy_history, p.past_medical_history
                FROM sys_user u
                JOIN patient_profile p ON p.user_id = u.id
                WHERE u.id = ?
                """, (rs, rowNum) -> {
            LocalDate birthDate = rs.getObject("birth_date", LocalDate.class);
            Integer age = birthDate == null ? null : Period.between(birthDate, LocalDate.now()).getYears();
            return new PatientProfileView(
                    rs.getLong("id"),
                    rs.getString("username"),
                    rs.getString("display_name"),
                    rs.getString("nickname"),
                    rs.getString("gender"),
                    birthDate,
                    age,
                    rs.getBigDecimal("height_cm"),
                    rs.getBigDecimal("weight_kg"),
                    rs.getString("allergy_history"),
                    rs.getString("past_medical_history"),
                    rs.getString("phone"),
                    rs.getString("email")
            );
        }, userId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void updateProfile(long userId, String nickname, String gender, LocalDate birthDate,
                              java.math.BigDecimal heightCm, java.math.BigDecimal weightKg,
                              String allergyHistory, String pastMedicalHistory) {
        jdbcTemplate.update("""
                UPDATE patient_profile
                SET nickname = ?, gender = ?, birth_date = ?, height_cm = ?, weight_kg = ?,
                    allergy_history = ?, past_medical_history = ?
                WHERE user_id = ?
                """, nickname, gender, birthDate == null ? null : java.sql.Date.valueOf(birthDate),
                heightCm, weightKg, allergyHistory, pastMedicalHistory, userId);
    }

    public void updateContact(long userId, String displayName, String phone, String email) {
        jdbcTemplate.update("""
                UPDATE sys_user SET display_name = ?, phone = ?, email = ? WHERE id = ?
                """, displayName, phone, email, userId);
    }

    public boolean phoneUsedByOther(String phone, long userId) {
        if (phone == null || phone.isBlank()) {
            return false;
        }
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_user WHERE phone = ? AND id <> ?", Long.class, phone, userId);
        return count != null && count > 0;
    }
}
