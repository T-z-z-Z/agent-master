package com.chengming.med.modules.doctorsettings;

import com.chengming.med.modules.doctorsettings.dto.DepartmentView;
import com.chengming.med.modules.doctorsettings.dto.DoctorProfileView;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class DoctorSettingsRepository {

    private final JdbcTemplate jdbcTemplate;

    public DoctorSettingsRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public DoctorProfileView find(long userId) {
        List<DoctorProfileView> rows = jdbcTemplate.query("""
                SELECT u.id, u.username, u.phone, u.email, dp.real_name, dp.title, dp.introduction,
                       dp.department_id, d.name AS department_name, dp.work_status
                FROM sys_user u
                JOIN doctor_profile dp ON dp.user_id = u.id
                LEFT JOIN department d ON d.id = dp.department_id
                WHERE u.id = ?
                """, (rs, rowNum) -> new DoctorProfileView(
                rs.getLong("id"), rs.getString("username"), rs.getString("real_name"),
                rs.getString("title"), rs.getString("introduction"),
                rs.getObject("department_id", Long.class), rs.getString("department_name"),
                rs.getString("work_status"), rs.getString("phone"), rs.getString("email")), userId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void updateProfile(long userId, String realName, String title, String introduction,
                              String phone, String email) {
        jdbcTemplate.update("""
                UPDATE doctor_profile SET real_name = ?, title = ?, introduction = ? WHERE user_id = ?
                """, realName, title, introduction, userId);
        jdbcTemplate.update("""
                UPDATE sys_user SET display_name = ?, phone = ?, email = ? WHERE id = ?
                """, realName, phone, email, userId);
    }

    public void updateWorkStatus(long userId, String status) {
        jdbcTemplate.update("UPDATE doctor_profile SET work_status = ? WHERE user_id = ?", status, userId);
    }

    public boolean phoneUsedByOther(String phone, long userId) {
        if (phone == null || phone.isBlank()) {
            return false;
        }
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_user WHERE phone = ? AND id <> ?", Long.class, phone, userId);
        return count != null && count > 0;
    }

    public List<DepartmentView> departments() {
        return jdbcTemplate.query("""
                SELECT id, code, name FROM department WHERE status = 'active' ORDER BY sort_order, id
                """, (rs, rowNum) -> new DepartmentView(
                rs.getLong("id"), rs.getString("code"), rs.getString("name")));
    }
}
