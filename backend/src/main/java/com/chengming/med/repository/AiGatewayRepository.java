package com.chengming.med.repository;

import com.chengming.med.domain.ai.ModelConfigRow;
import com.chengming.med.domain.ai.PromptTemplateRow;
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
public class AiGatewayRepository {

    private final JdbcTemplate jdbcTemplate;

    public AiGatewayRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public ModelConfigRow findDefaultModel() {
        List<ModelConfigRow> rows = jdbcTemplate.query("""
                SELECT id, provider, model_name, timeout_ms, temperature, max_tokens
                FROM model_config
                WHERE status = 'active'
                ORDER BY is_default DESC, id ASC
                LIMIT 1
                """, (rs, rowNum) -> new ModelConfigRow(
                rs.getLong("id"),
                rs.getString("provider"),
                rs.getString("model_name"),
                rs.getInt("timeout_ms"),
                rs.getBigDecimal("temperature"),
                rs.getInt("max_tokens")
        ));
        return rows.isEmpty() ? null : rows.get(0);
    }

    public PromptTemplateRow findActivePrompt(String taskType) {
        List<PromptTemplateRow> rows = jdbcTemplate.query("""
                SELECT id, system_prompt, user_prompt_template
                FROM prompt_template
                WHERE task_type = ? AND status = 'active'
                ORDER BY version DESC
                LIMIT 1
                """, (rs, rowNum) -> new PromptTemplateRow(
                rs.getLong("id"),
                rs.getString("system_prompt"),
                rs.getString("user_prompt_template")
        ), taskType);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public long insertCallLog(String scene, String taskType, Long modelConfigId, Long promptTemplateId,
                              LocalDateTime startedAt, LocalDateTime finishedAt, int latencyMs,
                              String status, boolean degraded, int promptTokens, int completionTokens,
                              int totalTokens, String bizType, Long bizId,
                              String inputDigest, String outputDigest, String errorMessage) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO model_call_log
                        (scene, task_type, model_config_id, prompt_template_id, started_at, finished_at,
                         latency_ms, status, degraded, prompt_tokens, completion_tokens, total_tokens,
                         biz_type, biz_id, input_digest, output_digest, error_message)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, scene);
            ps.setString(2, taskType);
            ps.setObject(3, modelConfigId);
            ps.setObject(4, promptTemplateId);
            ps.setTimestamp(5, Timestamp.valueOf(startedAt));
            ps.setTimestamp(6, finishedAt == null ? null : Timestamp.valueOf(finishedAt));
            ps.setInt(7, latencyMs);
            ps.setString(8, status);
            ps.setBoolean(9, degraded);
            ps.setInt(10, promptTokens);
            ps.setInt(11, completionTokens);
            ps.setInt(12, totalTokens);
            ps.setString(13, bizType);
            ps.setObject(14, bizId);
            ps.setString(15, inputDigest);
            ps.setString(16, outputDigest);
            ps.setString(17, errorMessage);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0 : key.longValue();
    }
}
