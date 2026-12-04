package com.chengming.med.modules.dashboard;

import com.chengming.med.modules.dashboard.dto.DistributionItem;
import com.chengming.med.modules.dashboard.dto.DoctorRankItem;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class DashboardRepository {

    private final JdbcTemplate jdbcTemplate;

    public DashboardRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long count(String sql, Object... args) {
        Long total = jdbcTemplate.queryForObject(sql, Long.class, args);
        return total == null ? 0 : total;
    }

    public double averageLatencyToday() {
        Double value = jdbcTemplate.queryForObject("""
                SELECT COALESCE(AVG(latency_ms), 0) FROM model_call_log WHERE started_at >= ?
                """, Double.class, Timestamp.valueOf(LocalDate.now().atStartOfDay()));
        return value == null ? 0 : value;
    }

    public Map<String, Long> consultationTrend(int days) {
        return trend("""
                SELECT DATE_FORMAT(created_at, '%Y-%m-%d') AS day, COUNT(*) AS total
                FROM consultation WHERE created_at >= ?
                GROUP BY day ORDER BY day
                """, days);
    }

    public Map<String, Long> aiCallTrend(int days) {
        return trend("""
                SELECT DATE_FORMAT(started_at, '%Y-%m-%d') AS day, COUNT(*) AS total
                FROM model_call_log WHERE started_at >= ?
                GROUP BY day ORDER BY day
                """, days);
    }

    public Map<String, Long> completedTrend(int days) {
        return trend("""
                SELECT DATE_FORMAT(completed_at, '%Y-%m-%d') AS day, COUNT(*) AS total
                FROM consultation WHERE completed_at >= ?
                GROUP BY day ORDER BY day
                """, days);
    }

    private Map<String, Long> trend(String sql, int days) {
        Map<String, Long> result = new LinkedHashMap<>();
        jdbcTemplate.query(sql, rs -> {
            result.put(rs.getString("day"), rs.getLong("total"));
        }, Timestamp.valueOf(LocalDate.now().minusDays(days - 1L).atStartOfDay()));
        return result;
    }

    public List<DistributionItem> symptomDistribution(int days) {
        return jdbcTemplate.query("""
                SELECT COALESCE(symptom_category, '其他') AS name, COUNT(*) AS total
                FROM consultation WHERE created_at >= ?
                GROUP BY name ORDER BY total DESC LIMIT 8
                """, (rs, rowNum) -> new DistributionItem(rs.getString("name"), rs.getLong("total")),
                Timestamp.valueOf(LocalDate.now().minusDays(days - 1L).atStartOfDay()));
    }

    public List<DoctorRankItem> doctorRanking(int days) {
        return jdbcTemplate.query("""
                SELECT c.doctor_id, u.display_name, d.name AS department_name, COUNT(*) AS completed
                FROM consultation c
                JOIN sys_user u ON u.id = c.doctor_id
                LEFT JOIN doctor_profile dp ON dp.user_id = c.doctor_id
                LEFT JOIN department d ON d.id = dp.department_id
                WHERE c.status = 'completed' AND c.completed_at >= ? AND c.doctor_id IS NOT NULL
                GROUP BY c.doctor_id, u.display_name, d.name
                ORDER BY completed DESC, c.doctor_id ASC
                LIMIT 5
                """, (rs, rowNum) -> new DoctorRankItem(
                rs.getLong("doctor_id"), rs.getString("display_name"),
                rs.getString("department_name"), rs.getLong("completed")),
                Timestamp.valueOf(LocalDate.now().minusDays(days - 1L).atStartOfDay()));
    }

    public long overduePending(int timeoutHours) {
        return count("""
                SELECT COUNT(*) FROM consultation
                WHERE status = 'pending' AND submitted_at < ?
                """, Timestamp.valueOf(LocalDateTime.now().minusHours(timeoutHours)));
    }
}
