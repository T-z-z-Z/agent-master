package com.chengming.med.modules.demodata;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class DemoDataRepository {

    private final JdbcTemplate jdbcTemplate;

    public DemoDataRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public SeedState state() {
        List<SeedState> rows = jdbcTemplate.query("""
                SELECT seed_key, seed_version, status, seeded_at, detail
                FROM demo_seed_state ORDER BY id DESC LIMIT 1
                """, (rs, rowNum) -> new SeedState(
                rs.getString("seed_key"), rs.getInt("seed_version"), rs.getString("status"),
                rs.getObject("seeded_at", LocalDateTime.class), rs.getString("detail")));
        return rows.isEmpty() ? null : rows.get(0);
    }

    public Map<String, Long> counts() {
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("departments", count("department"));
        counts.put("users", count("sys_user"));
        counts.put("knowledge", count("knowledge_item"));
        counts.put("cases", count("case_library"));
        counts.put("consultations", count("consultation"));
        counts.put("medicalRecords", count("medical_record"));
        counts.put("healthRecords", count("health_record"));
        counts.put("modelCalls", count("model_call_log"));
        return counts;
    }

    private long count(String table) {
        Long total = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM `" + table + "`", Long.class);
        return total == null ? 0 : total;
    }

    public record SeedState(String seedKey, int seedVersion, String status,
                            LocalDateTime seededAt, String detail) {
    }
}
