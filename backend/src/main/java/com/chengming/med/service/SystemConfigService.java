package com.chengming.med.service;

import com.chengming.med.dto.config.ConfigItem;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;


/**
 * 系统参数读取与更新。阈值、免责声明、演示模式等全部从此处读取，避免散落在业务代码中。
 */
@Service
public class SystemConfigService {

    private final JdbcTemplate jdbcTemplate;

    public SystemConfigService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public String getString(String key, String defaultValue) {
        List<String> values = jdbcTemplate.query(
                "SELECT config_value FROM system_config WHERE config_key = ?",
                (rs, rowNum) -> rs.getString(1), key);
        return values.isEmpty() ? defaultValue : values.get(0);
    }

    public int getInt(String key, int defaultValue) {
        String value = getString(key, null);
        if (value == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }

    public boolean getBoolean(String key, boolean defaultValue) {
        String value = getString(key, null);
        return value == null ? defaultValue : Boolean.parseBoolean(value.trim());
    }

    public List<ConfigItem> list() {
        return jdbcTemplate.query("""
                SELECT id, config_group, config_key, config_value, value_type, description, updated_by, updated_at
                FROM system_config ORDER BY config_group, config_key
                """, (rs, rowNum) -> new ConfigItem(
                rs.getLong("id"),
                rs.getString("config_group"),
                rs.getString("config_key"),
                rs.getString("config_value"),
                rs.getString("value_type"),
                rs.getString("description"),
                rs.getObject("updated_by", Long.class),
                rs.getObject("updated_at", java.time.LocalDateTime.class)
        ));
    }

    public void update(String key, String value, Long updatedBy) {
        int changed = jdbcTemplate.update(
                "UPDATE system_config SET config_value = ?, updated_by = ? WHERE config_key = ?",
                value, updatedBy, key);
        if (changed == 0) {
            jdbcTemplate.update("""
                    INSERT INTO system_config (config_group, config_key, config_value, value_type, updated_by)
                    VALUES ('custom', ?, ?, 'string', ?)
                    """, key, value, updatedBy);
        }
    }

    public String disclaimer() {
        return getString("disclaimer.text",
                "本平台为教学演示系统，AI 生成内容仅供参考，不能替代执业医师的诊断与治疗。");
    }
}
