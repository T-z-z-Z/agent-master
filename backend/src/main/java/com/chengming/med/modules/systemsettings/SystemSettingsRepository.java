package com.chengming.med.modules.systemsettings;

import com.chengming.med.modules.systemsettings.dto.ModelConfigView;
import com.chengming.med.modules.systemsettings.dto.PermissionItem;
import com.chengming.med.modules.systemsettings.dto.RolePermissionView;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;

@Repository
public class SystemSettingsRepository {

    private final JdbcTemplate jdbcTemplate;

    public SystemSettingsRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<RolePermissionView> roles() {
        List<RolePermissionView> roles = jdbcTemplate.query("""
                SELECT id, code, name FROM sys_role WHERE status = 'active' ORDER BY id
                """, (rs, rowNum) -> new RolePermissionView(
                rs.getLong("id"), rs.getString("code"), rs.getString("name"), new ArrayList<>()));
        List<RolePermissionView> result = new ArrayList<>();
        for (RolePermissionView role : roles) {
            List<String> permissions = jdbcTemplate.queryForList("""
                    SELECT p.code FROM sys_permission p
                    JOIN sys_role_permission rp ON rp.permission_id = p.id
                    WHERE rp.role_id = ? ORDER BY p.id
                    """, String.class, role.id());
            result.add(new RolePermissionView(role.id(), role.code(), role.name(), permissions));
        }
        return result;
    }

    public List<PermissionItem> permissions() {
        return jdbcTemplate.query("""
                SELECT code, name, resource, action_name FROM sys_permission ORDER BY id
                """, (rs, rowNum) -> new PermissionItem(
                rs.getString("code"), rs.getString("name"), rs.getString("resource"),
                rs.getString("action_name")));
    }

    public int countPermissionCodes(List<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return 0;
        }
        String placeholders = String.join(",", codes.stream().map(c -> "?").toList());
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_permission WHERE code IN (" + placeholders + ")",
                Integer.class, codes.toArray());
        return count == null ? 0 : count;
    }

    public void replaceRolePermissions(long roleId, List<String> codes) {
        jdbcTemplate.update("DELETE FROM sys_role_permission WHERE role_id = ?", roleId);
        for (String code : codes) {
            jdbcTemplate.update("""
                    INSERT INTO sys_role_permission (role_id, permission_id)
                    SELECT ?, id FROM sys_permission WHERE code = ?
                    """, roleId, code);
        }
    }

    public List<ModelConfigView> models() {
        return jdbcTemplate.query("""
                SELECT id, provider, model_name, is_default, timeout_ms, temperature, max_tokens,
                       fail_rate_threshold, latency_threshold_ms, status
                FROM model_config ORDER BY is_default DESC, id
                """, (rs, rowNum) -> new ModelConfigView(
                rs.getLong("id"), rs.getString("provider"), rs.getString("model_name"),
                rs.getBoolean("is_default"), rs.getInt("timeout_ms"), rs.getBigDecimal("temperature"),
                rs.getInt("max_tokens"), rs.getBigDecimal("fail_rate_threshold"),
                rs.getInt("latency_threshold_ms"), rs.getString("status")));
    }

    public void updateModel(long id, Integer timeoutMs, java.math.BigDecimal temperature,
                            Integer maxTokens, java.math.BigDecimal failRateThreshold,
                            Integer latencyThresholdMs) {
        jdbcTemplate.update("""
                UPDATE model_config
                SET timeout_ms = COALESCE(?, timeout_ms),
                    temperature = COALESCE(?, temperature),
                    max_tokens = COALESCE(?, max_tokens),
                    fail_rate_threshold = COALESCE(?, fail_rate_threshold),
                    latency_threshold_ms = COALESCE(?, latency_threshold_ms)
                WHERE id = ?
                """, timeoutMs, temperature, maxTokens, failRateThreshold, latencyThresholdMs, id);
    }

    public boolean modelExists(long id) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM model_config WHERE id = ?", Long.class, id);
        return count != null && count > 0;
    }
}
