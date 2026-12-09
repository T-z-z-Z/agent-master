-- 已初始化数据库的一次性更新：把默认模型从演示占位切换为 DeepSeek。
UPDATE `model_config`
SET `provider` = 'deepseek',
    `model_name` = 'deepseek-flash',
    `timeout_ms` = 30000,
    `latency_threshold_ms` = 15000,
    `updated_at` = NOW(3)
WHERE `id` = 1;
