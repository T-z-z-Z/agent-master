-- ============================================================
-- 澄明医疗 · AI 智能医疗平台
-- MySQL 8.0+ 建库建表脚本
-- 字符集：utf8mb4 / utf8mb4_0900_ai_ci
-- 说明：本脚本会删除并重建全部业务表，仅用于演示环境初始化。
-- ============================================================

SET NAMES utf8mb4;
SET SESSION sql_mode = 'STRICT_TRANS_TABLES,NO_ZERO_DATE,NO_ZERO_IN_DATE,ERROR_FOR_DIVISION_BY_ZERO';
SET FOREIGN_KEY_CHECKS = 0;

CREATE DATABASE IF NOT EXISTS `chengming_med`
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_0900_ai_ci;

USE `chengming_med`;

DROP TABLE IF EXISTS `notification`;
DROP TABLE IF EXISTS `favorite`;
DROP TABLE IF EXISTS `bad_case`;
DROP TABLE IF EXISTS `quality_review`;
DROP TABLE IF EXISTS `consultation_similar_case`;
DROP TABLE IF EXISTS `case_library`;
DROP TABLE IF EXISTS `medical_record_template`;
DROP TABLE IF EXISTS `medical_record_history`;
DROP TABLE IF EXISTS `medical_record`;
DROP TABLE IF EXISTS `health_record`;
DROP TABLE IF EXISTS `health_consultation`;
DROP TABLE IF EXISTS `consultation_status_log`;
DROP TABLE IF EXISTS `consultation_symptom`;
DROP TABLE IF EXISTS `consultation_message`;
DROP TABLE IF EXISTS `consultation`;
DROP TABLE IF EXISTS `model_call_log`;
DROP TABLE IF EXISTS `model_config`;
DROP TABLE IF EXISTS `prompt_template`;
DROP TABLE IF EXISTS `report`;
DROP TABLE IF EXISTS `knowledge_chunk`;
DROP TABLE IF EXISTS `knowledge_item`;
DROP TABLE IF EXISTS `knowledge_category`;
DROP TABLE IF EXISTS `doctor_profile`;
DROP TABLE IF EXISTS `patient_profile`;
DROP TABLE IF EXISTS `file_asset`;
DROP TABLE IF EXISTS `demo_seed_state`;
DROP TABLE IF EXISTS `system_config`;
DROP TABLE IF EXISTS `sys_audit_log`;
DROP TABLE IF EXISTS `sys_user_session`;
DROP TABLE IF EXISTS `sys_role_permission`;
DROP TABLE IF EXISTS `sys_user_role`;
DROP TABLE IF EXISTS `sys_permission`;
DROP TABLE IF EXISTS `sys_role`;
DROP TABLE IF EXISTS `sys_user`;
DROP TABLE IF EXISTS `department`;

SET FOREIGN_KEY_CHECKS = 1;

-- ============================================================
-- 1. 组织与账号权限
-- ============================================================

CREATE TABLE `department` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '科室ID',
  `code` VARCHAR(32) NOT NULL COMMENT '科室编码，如 respiratory',
  `name` VARCHAR(64) NOT NULL COMMENT '科室名称',
  `description` VARCHAR(255) DEFAULT NULL COMMENT '科室说明',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序值',
  `status` ENUM('active','disabled') NOT NULL DEFAULT 'active' COMMENT '状态',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_department_code` (`code`),
  UNIQUE KEY `uk_department_name` (`name`),
  KEY `idx_department_status_sort` (`status`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='科室字典';

CREATE TABLE `sys_user` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '用户ID',
  `username` VARCHAR(64) NOT NULL COMMENT '登录账号',
  `password_hash` VARCHAR(255) NOT NULL COMMENT '密码哈希，演示账号统一为 demo1234',
  `role_type` ENUM('patient','doctor','admin') NOT NULL COMMENT '粗粒度角色类型，用于端路由与资料表归属',
  `display_name` VARCHAR(64) NOT NULL COMMENT '列表展示名称',
  `phone` VARCHAR(20) DEFAULT NULL COMMENT '手机号，演示数据为虚构号码',
  `email` VARCHAR(128) DEFAULT NULL COMMENT '邮箱',
  `status` ENUM('active','disabled','deleted') NOT NULL DEFAULT 'active' COMMENT '账号状态',
  `last_login_at` DATETIME(3) DEFAULT NULL COMMENT '最后登录时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `deleted_at` DATETIME(3) DEFAULT NULL COMMENT '注销时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_username` (`username`),
  UNIQUE KEY `uk_user_phone` (`phone`),
  KEY `idx_user_role_status` (`role_type`, `status`),
  KEY `idx_user_created_at` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='三端统一账号表';

CREATE TABLE `sys_role` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '角色ID',
  `code` VARCHAR(64) NOT NULL COMMENT '角色编码',
  `name` VARCHAR(64) NOT NULL COMMENT '角色名称',
  `description` VARCHAR(255) DEFAULT NULL COMMENT '角色说明',
  `is_system` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否为系统内置角色',
  `status` ENUM('active','disabled') NOT NULL DEFAULT 'active' COMMENT '状态',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色表';

CREATE TABLE `sys_permission` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '权限ID',
  `code` VARCHAR(128) NOT NULL COMMENT '权限编码，如 admin.knowledge.manage',
  `name` VARCHAR(64) NOT NULL COMMENT '权限名称',
  `resource` VARCHAR(64) NOT NULL COMMENT '资源对象',
  `action_name` VARCHAR(64) NOT NULL COMMENT '操作动作',
  `description` VARCHAR(255) DEFAULT NULL COMMENT '权限说明',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_permission_code` (`code`),
  KEY `idx_permission_resource` (`resource`, `action_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='权限点表';

CREATE TABLE `sys_user_role` (
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
  `role_id` BIGINT UNSIGNED NOT NULL COMMENT '角色ID',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '绑定时间',
  PRIMARY KEY (`user_id`, `role_id`),
  KEY `idx_user_role_role` (`role_id`),
  CONSTRAINT `fk_user_role_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_user_role_role` FOREIGN KEY (`role_id`) REFERENCES `sys_role` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户角色关系表';

CREATE TABLE `sys_role_permission` (
  `role_id` BIGINT UNSIGNED NOT NULL COMMENT '角色ID',
  `permission_id` BIGINT UNSIGNED NOT NULL COMMENT '权限ID',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '绑定时间',
  PRIMARY KEY (`role_id`, `permission_id`),
  KEY `idx_role_perm_permission` (`permission_id`),
  CONSTRAINT `fk_role_perm_role` FOREIGN KEY (`role_id`) REFERENCES `sys_role` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_role_perm_permission` FOREIGN KEY (`permission_id`) REFERENCES `sys_permission` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色权限关系表';

CREATE TABLE `sys_user_session` (
  `id` CHAR(36) NOT NULL COMMENT '会话ID（UUID）',
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
  `token_hash` CHAR(64) NOT NULL COMMENT '会话凭证哈希，禁止保存明文令牌',
  `issued_at` DATETIME(3) NOT NULL COMMENT '签发时间',
  `expires_at` DATETIME(3) NOT NULL COMMENT '过期时间',
  `revoked_at` DATETIME(3) DEFAULT NULL COMMENT '失效时间',
  `revoked_reason` VARCHAR(64) DEFAULT NULL COMMENT '失效原因，如 logout/disabled/password_changed',
  `ip` VARCHAR(45) DEFAULT NULL COMMENT '登录IP',
  `user_agent` VARCHAR(255) DEFAULT NULL COMMENT '客户端信息',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_session_token_hash` (`token_hash`),
  KEY `idx_session_user_expires` (`user_id`, `expires_at`),
  CONSTRAINT `fk_session_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='登录会话表';

CREATE TABLE `sys_audit_log` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '日志ID',
  `actor_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '操作人ID，系统操作为空',
  `actor_name` VARCHAR(64) NOT NULL COMMENT '操作人名称快照',
  `action` VARCHAR(64) NOT NULL COMMENT '动作编码',
  `target_type` VARCHAR(64) NOT NULL COMMENT '对象类型',
  `target_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '对象ID',
  `before_summary` JSON DEFAULT NULL COMMENT '变更前摘要',
  `after_summary` JSON DEFAULT NULL COMMENT '变更后摘要',
  `result_status` ENUM('success','failure') NOT NULL DEFAULT 'success' COMMENT '操作结果',
  `ip` VARCHAR(45) DEFAULT NULL COMMENT '操作IP',
  `user_agent` VARCHAR(255) DEFAULT NULL COMMENT '客户端信息',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '操作时间',
  PRIMARY KEY (`id`),
  KEY `idx_audit_actor_time` (`actor_id`, `created_at`),
  KEY `idx_audit_action_time` (`action`, `created_at`),
  CONSTRAINT `fk_audit_actor` FOREIGN KEY (`actor_id`) REFERENCES `sys_user` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='全平台唯一审计日志';

CREATE TABLE `system_config` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '配置ID',
  `config_group` VARCHAR(64) NOT NULL COMMENT '配置分组',
  `config_key` VARCHAR(128) NOT NULL COMMENT '配置键',
  `config_value` TEXT NOT NULL COMMENT '配置值',
  `value_type` ENUM('string','int','decimal','boolean','json') NOT NULL DEFAULT 'string' COMMENT '值类型',
  `description` VARCHAR(255) DEFAULT NULL COMMENT '配置说明',
  `updated_by` BIGINT UNSIGNED DEFAULT NULL COMMENT '最后修改人',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_config_key` (`config_key`),
  KEY `idx_config_group` (`config_group`),
  CONSTRAINT `fk_config_updater` FOREIGN KEY (`updated_by`) REFERENCES `sys_user` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统参数配置';

CREATE TABLE `demo_seed_state` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '种子记录ID',
  `seed_key` VARCHAR(64) NOT NULL COMMENT '种子批次标识',
  `seed_version` INT NOT NULL COMMENT '种子版本',
  `status` ENUM('pending','running','completed','failed') NOT NULL DEFAULT 'pending' COMMENT '执行状态',
  `seeded_at` DATETIME(3) DEFAULT NULL COMMENT '完成时间',
  `detail` JSON DEFAULT NULL COMMENT '生成数量与结果摘要',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_seed_key` (`seed_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='演示数据初始化状态';

-- ============================================================
-- 2. 患者与医生资料
-- ============================================================

CREATE TABLE `file_asset` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '文件ID',
  `uploader_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '上传人',
  `original_name` VARCHAR(255) NOT NULL COMMENT '原始文件名',
  `storage_key` VARCHAR(512) NOT NULL COMMENT '存储键，不直接暴露真实路径',
  `mime_type` VARCHAR(128) NOT NULL COMMENT 'MIME 类型',
  `file_size` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '文件大小（字节）',
  `sha256` CHAR(64) DEFAULT NULL COMMENT '文件摘要',
  `purpose` ENUM('report','knowledge','avatar','other') NOT NULL DEFAULT 'other' COMMENT '文件用途',
  `status` ENUM('active','deleted') NOT NULL DEFAULT 'active' COMMENT '状态',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '上传时间',
  `deleted_at` DATETIME(3) DEFAULT NULL COMMENT '删除时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_file_storage_key` (`storage_key`),
  KEY `idx_file_uploader` (`uploader_id`),
  KEY `idx_file_purpose_status` (`purpose`, `status`),
  CONSTRAINT `chk_file_size` CHECK (`file_size` >= 0),
  CONSTRAINT `fk_file_uploader` FOREIGN KEY (`uploader_id`) REFERENCES `sys_user` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='上传文件元数据';

CREATE TABLE `patient_profile` (
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '患者账号ID',
  `nickname` VARCHAR(64) NOT NULL COMMENT '昵称',
  `gender` ENUM('female','male','other','unknown') NOT NULL DEFAULT 'unknown' COMMENT '性别',
  `birth_date` DATE DEFAULT NULL COMMENT '出生日期，年龄由应用层计算',
  `height_cm` DECIMAL(5,1) DEFAULT NULL COMMENT '身高（厘米）',
  `weight_kg` DECIMAL(5,1) DEFAULT NULL COMMENT '体重（千克）',
  `allergy_history` TEXT DEFAULT NULL COMMENT '过敏史',
  `past_medical_history` TEXT DEFAULT NULL COMMENT '既往病史',
  `avatar_file_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '头像文件',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`user_id`),
  KEY `idx_patient_nickname` (`nickname`),
  KEY `idx_patient_avatar` (`avatar_file_id`),
  CONSTRAINT `fk_patient_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_patient_avatar` FOREIGN KEY (`avatar_file_id`) REFERENCES `file_asset` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='患者资料与健康基础信息';

CREATE TABLE `doctor_profile` (
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '医生账号ID',
  `department_id` BIGINT UNSIGNED NOT NULL COMMENT '所属科室',
  `real_name` VARCHAR(64) NOT NULL COMMENT '医生姓名',
  `title` VARCHAR(64) NOT NULL COMMENT '职称',
  `introduction` TEXT DEFAULT NULL COMMENT '个人简介',
  `avatar_file_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '头像文件',
  `work_status` ENUM('online','offline') NOT NULL DEFAULT 'online' COMMENT '接诊状态',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`user_id`),
  KEY `idx_doctor_department_status` (`department_id`, `work_status`),
  KEY `idx_doctor_avatar` (`avatar_file_id`),
  CONSTRAINT `fk_doctor_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_doctor_department` FOREIGN KEY (`department_id`) REFERENCES `department` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_doctor_avatar` FOREIGN KEY (`avatar_file_id`) REFERENCES `file_asset` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='医生资料与科室绑定';

-- ============================================================
-- 3. 知识库与病例库
-- ============================================================

CREATE TABLE `knowledge_category` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '分类ID',
  `name` VARCHAR(64) NOT NULL COMMENT '分类名称',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序值',
  `status` ENUM('active','disabled') NOT NULL DEFAULT 'active' COMMENT '状态',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_knowledge_category_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='知识分类';

CREATE TABLE `knowledge_item` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '知识ID',
  `title` VARCHAR(255) NOT NULL COMMENT '标题',
  `category_id` BIGINT UNSIGNED NOT NULL COMMENT '分类ID',
  `summary` VARCHAR(512) DEFAULT NULL COMMENT '摘要',
  `content` MEDIUMTEXT NOT NULL COMMENT '正文',
  `keywords` JSON DEFAULT NULL COMMENT '关键词数组',
  `source` VARCHAR(255) DEFAULT NULL COMMENT '来源说明',
  `status` ENUM('pending','published','rejected','offline','deleted') NOT NULL DEFAULT 'pending' COMMENT '状态',
  `file_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '原始文档',
  `uploaded_by` BIGINT UNSIGNED DEFAULT NULL COMMENT '上传人',
  `reviewed_by` BIGINT UNSIGNED DEFAULT NULL COMMENT '审核人',
  `review_reason` VARCHAR(512) DEFAULT NULL COMMENT '驳回原因',
  `published_at` DATETIME(3) DEFAULT NULL COMMENT '发布时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `deleted_at` DATETIME(3) DEFAULT NULL COMMENT '软删除时间',
  PRIMARY KEY (`id`),
  KEY `idx_knowledge_status_category` (`status`, `category_id`),
  KEY `idx_knowledge_published_at` (`published_at`),
  KEY `idx_knowledge_file` (`file_id`),
  KEY `idx_knowledge_uploader` (`uploaded_by`),
  KEY `idx_knowledge_reviewer` (`reviewed_by`),
  FULLTEXT KEY `ft_knowledge_search` (`title`, `summary`, `content`) WITH PARSER ngram,
  CONSTRAINT `fk_knowledge_category` FOREIGN KEY (`category_id`) REFERENCES `knowledge_category` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_knowledge_file` FOREIGN KEY (`file_id`) REFERENCES `file_asset` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_knowledge_uploader` FOREIGN KEY (`uploaded_by`) REFERENCES `sys_user` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_knowledge_reviewer` FOREIGN KEY (`reviewed_by`) REFERENCES `sys_user` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='知识内容，只有 published 可被检索';

CREATE TABLE `knowledge_chunk` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '切分块ID',
  `knowledge_id` BIGINT UNSIGNED NOT NULL COMMENT '知识ID',
  `chunk_index` INT NOT NULL COMMENT '块序号，从0开始',
  `content` TEXT NOT NULL COMMENT '切分内容',
  `token_count` INT NOT NULL DEFAULT 0 COMMENT '估算Token数',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_knowledge_chunk` (`knowledge_id`, `chunk_index`),
  FULLTEXT KEY `ft_knowledge_chunk_content` (`content`) WITH PARSER ngram,
  CONSTRAINT `fk_chunk_knowledge` FOREIGN KEY (`knowledge_id`) REFERENCES `knowledge_item` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='知识检索切分块';

CREATE TABLE `case_library` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '病例ID',
  `case_no` VARCHAR(32) NOT NULL COMMENT '病例编号',
  `department_id` BIGINT UNSIGNED NOT NULL COMMENT '所属科室',
  `patient_age` TINYINT UNSIGNED NOT NULL COMMENT '患者年龄',
  `patient_gender` ENUM('female','male','other','unknown') NOT NULL DEFAULT 'unknown' COMMENT '患者性别',
  `chief_complaint` VARCHAR(255) NOT NULL COMMENT '主诉',
  `key_symptoms` TEXT NOT NULL COMMENT '关键症状',
  `diagnosis` VARCHAR(255) NOT NULL COMMENT '诊断结论',
  `summary` TEXT DEFAULT NULL COMMENT '病例摘要',
  `status` ENUM('active','disabled') NOT NULL DEFAULT 'active' COMMENT '状态',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_case_no` (`case_no`),
  KEY `idx_case_department` (`department_id`, `status`),
  KEY `idx_case_diagnosis` (`diagnosis`),
  FULLTEXT KEY `ft_case_search` (`chief_complaint`, `key_symptoms`, `diagnosis`) WITH PARSER ngram,
  CONSTRAINT `fk_case_department` FOREIGN KEY (`department_id`) REFERENCES `department` (`id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='相似病例演示库';

-- ============================================================
-- 4. 问诊与健康服务
-- ============================================================

CREATE TABLE `consultation` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '问诊ID',
  `consultation_no` VARCHAR(32) NOT NULL COMMENT '问诊单号，如 C-2041',
  `patient_id` BIGINT UNSIGNED NOT NULL COMMENT '患者ID',
  `department_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '最终接诊科室，提交复核后写入',
  `suggested_department_id` BIGINT UNSIGNED DEFAULT NULL COMMENT 'AI建议科室',
  `doctor_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '接诊医生',
  `status` ENUM('draft','in_progress','pending','processing','completed','closed') NOT NULL DEFAULT 'draft' COMMENT '问诊单状态',
  `risk_level` ENUM('low','medium','high') NOT NULL DEFAULT 'low' COMMENT '风险等级',
  `chief_complaint` VARCHAR(255) DEFAULT NULL COMMENT '主诉',
  `symptom_summary` TEXT DEFAULT NULL COMMENT '症状摘要',
  `ai_analysis` TEXT DEFAULT NULL COMMENT 'AI 分析',
  `ai_advice` TEXT DEFAULT NULL COMMENT 'AI 就诊建议',
  `urgency` VARCHAR(64) DEFAULT NULL COMMENT '紧急程度',
  `symptom_category` VARCHAR(64) DEFAULT NULL COMMENT '统一症状分类，供看板统计',
  `close_reason` VARCHAR(255) DEFAULT NULL COMMENT '关闭原因',
  `submitted_at` DATETIME(3) DEFAULT NULL COMMENT '提交复核时间',
  `accepted_at` DATETIME(3) DEFAULT NULL COMMENT '医生接诊时间',
  `completed_at` DATETIME(3) DEFAULT NULL COMMENT '完成时间',
  `closed_at` DATETIME(3) DEFAULT NULL COMMENT '关闭时间',
  `version` INT NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_consultation_no` (`consultation_no`),
  KEY `idx_consultation_patient_status` (`patient_id`, `status`, `created_at`),
  KEY `idx_consultation_dept_status` (`department_id`, `status`, `submitted_at`),
  KEY `idx_consultation_doctor_status` (`doctor_id`, `status`),
  KEY `idx_consultation_suggested_dept` (`suggested_department_id`),
  KEY `idx_consultation_risk` (`risk_level`, `status`),
  CONSTRAINT `chk_consultation_version` CHECK (`version` >= 1),
  CONSTRAINT `fk_consultation_patient` FOREIGN KEY (`patient_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_consultation_department` FOREIGN KEY (`department_id`) REFERENCES `department` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_consultation_suggested_department` FOREIGN KEY (`suggested_department_id`) REFERENCES `department` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_consultation_doctor` FOREIGN KEY (`doctor_id`) REFERENCES `sys_user` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='问诊单核心业务实体';

CREATE TABLE `consultation_message` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '消息ID',
  `consultation_id` BIGINT UNSIGNED NOT NULL COMMENT '问诊ID',
  `sender_type` ENUM('patient','ai','doctor','system') NOT NULL COMMENT '发送方类型',
  `sender_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '发送人ID，AI/系统为空',
  `message_type` ENUM('text','summary','system') NOT NULL DEFAULT 'text' COMMENT '消息类型',
  `content` TEXT NOT NULL COMMENT '消息内容',
  `sequence_no` INT NOT NULL COMMENT '问诊内顺序号',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '发送时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_consultation_message_seq` (`consultation_id`, `sequence_no`),
  KEY `idx_message_consultation_time` (`consultation_id`, `created_at`),
  CONSTRAINT `fk_message_consultation` FOREIGN KEY (`consultation_id`) REFERENCES `consultation` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='问诊对话消息';

CREATE TABLE `consultation_symptom` (
  `consultation_id` BIGINT UNSIGNED NOT NULL COMMENT '问诊ID',
  `chief_complaint` VARCHAR(255) DEFAULT NULL COMMENT '主诉',
  `duration_text` VARCHAR(64) DEFAULT NULL COMMENT '持续时间',
  `severity` ENUM('mild','moderate','severe') DEFAULT NULL COMMENT '严重程度',
  `temperature_c` DECIMAL(3,1) DEFAULT NULL COMMENT '体温（摄氏度）',
  `accompanying_symptoms` TEXT DEFAULT NULL COMMENT '伴随症状',
  `past_history` TEXT DEFAULT NULL COMMENT '既往史',
  `allergy_history` TEXT DEFAULT NULL COMMENT '过敏史',
  `medication_history` TEXT DEFAULT NULL COMMENT '用药情况',
  `symptom_category` VARCHAR(64) DEFAULT NULL COMMENT '统一症状分类',
  `slot_status` JSON DEFAULT NULL COMMENT '槽位完成情况',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`consultation_id`),
  CONSTRAINT `fk_symptom_consultation` FOREIGN KEY (`consultation_id`) REFERENCES `consultation` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='结构化症状槽位，一问诊一行';

CREATE TABLE `consultation_status_log` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '日志ID',
  `consultation_id` BIGINT UNSIGNED NOT NULL COMMENT '问诊ID',
  `from_status` VARCHAR(32) DEFAULT NULL COMMENT '原状态',
  `to_status` VARCHAR(32) NOT NULL COMMENT '新状态',
  `operator_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '操作人',
  `operator_name` VARCHAR(64) DEFAULT NULL COMMENT '操作人名称快照',
  `reason` VARCHAR(255) DEFAULT NULL COMMENT '操作原因',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '操作时间',
  PRIMARY KEY (`id`),
  KEY `idx_status_log_consultation` (`consultation_id`, `created_at`),
  KEY `idx_status_log_operator` (`operator_id`),
  CONSTRAINT `fk_status_log_consultation` FOREIGN KEY (`consultation_id`) REFERENCES `consultation` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_status_log_operator` FOREIGN KEY (`operator_id`) REFERENCES `sys_user` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='问诊状态流转日志';

CREATE TABLE `health_record` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '记录ID',
  `patient_id` BIGINT UNSIGNED NOT NULL COMMENT '患者ID',
  `metric_type` ENUM('blood_pressure','blood_glucose','weight','temperature','heart_rate','other') NOT NULL COMMENT '指标类型',
  `value_numeric` DECIMAL(10,2) NOT NULL COMMENT '主数值，血压为收缩压',
  `value_secondary` DECIMAL(10,2) DEFAULT NULL COMMENT '次数值，血压为舒张压',
  `unit` VARCHAR(20) NOT NULL COMMENT '单位',
  `measured_at` DATETIME(3) NOT NULL COMMENT '测量时间',
  `is_abnormal` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否异常',
  `note` VARCHAR(255) DEFAULT NULL COMMENT '备注',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_health_record_patient_metric_time` (`patient_id`, `metric_type`, `measured_at`),
  CONSTRAINT `fk_health_record_patient` FOREIGN KEY (`patient_id`) REFERENCES `sys_user` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='患者健康指标记录';

CREATE TABLE `report` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '报告ID',
  `patient_id` BIGINT UNSIGNED NOT NULL COMMENT '患者ID',
  `file_id` BIGINT UNSIGNED NOT NULL COMMENT '报告文件',
  `report_type` VARCHAR(64) NOT NULL COMMENT '报告类型，如血常规/胸片',
  `hospital` VARCHAR(128) DEFAULT NULL COMMENT '出具医院',
  `report_date` DATE DEFAULT NULL COMMENT '报告日期',
  `interpretation` MEDIUMTEXT DEFAULT NULL COMMENT '解读结果，由健康咨询写入',
  `interpreted_at` DATETIME(3) DEFAULT NULL COMMENT '解读时间',
  `interpreted_by` BIGINT UNSIGNED DEFAULT NULL COMMENT '解读人',
  `status` ENUM('uploaded','interpreted','deleted') NOT NULL DEFAULT 'uploaded' COMMENT '状态',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `deleted_at` DATETIME(3) DEFAULT NULL COMMENT '软删除时间',
  PRIMARY KEY (`id`),
  KEY `idx_report_patient_date` (`patient_id`, `report_date`),
  KEY `idx_report_file` (`file_id`),
  KEY `idx_report_interpreter` (`interpreted_by`),
  CONSTRAINT `fk_report_patient` FOREIGN KEY (`patient_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_report_file` FOREIGN KEY (`file_id`) REFERENCES `file_asset` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_report_interpreter` FOREIGN KEY (`interpreted_by`) REFERENCES `sys_user` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='检查报告，报告实体的唯一存储方';

CREATE TABLE `medical_record` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '病历ID',
  `consultation_id` BIGINT UNSIGNED NOT NULL COMMENT '问诊ID，一单一病历',
  `patient_id` BIGINT UNSIGNED NOT NULL COMMENT '患者ID',
  `doctor_id` BIGINT UNSIGNED NOT NULL COMMENT '医生ID',
  `chief_complaint` TEXT NOT NULL COMMENT '主诉',
  `present_illness` TEXT NOT NULL COMMENT '现病史',
  `diagnosis_opinion` TEXT NOT NULL COMMENT '诊断意见',
  `medical_advice` TEXT NOT NULL COMMENT '医嘱',
  `status` ENUM('draft','published') NOT NULL DEFAULT 'draft' COMMENT '状态',
  `published_at` DATETIME(3) DEFAULT NULL COMMENT '发布时间',
  `last_modified_by` BIGINT UNSIGNED DEFAULT NULL COMMENT '最后修改人',
  `version` INT NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_medical_record_consultation` (`consultation_id`),
  KEY `idx_medical_record_patient_time` (`patient_id`, `created_at`),
  KEY `idx_medical_record_doctor_time` (`doctor_id`, `created_at`),
  KEY `idx_medical_record_modifier` (`last_modified_by`),
  FULLTEXT KEY `ft_medical_record_search` (`chief_complaint`, `present_illness`, `diagnosis_opinion`, `medical_advice`) WITH PARSER ngram,
  CONSTRAINT `chk_medical_record_version` CHECK (`version` >= 1),
  CONSTRAINT `fk_medical_record_consultation` FOREIGN KEY (`consultation_id`) REFERENCES `consultation` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_medical_record_patient` FOREIGN KEY (`patient_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_medical_record_doctor` FOREIGN KEY (`doctor_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_medical_record_modifier` FOREIGN KEY (`last_modified_by`) REFERENCES `sys_user` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='病历，一问诊唯一一份';

CREATE TABLE `medical_record_history` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '修改记录ID',
  `medical_record_id` BIGINT UNSIGNED NOT NULL COMMENT '病历ID',
  `changed_by` BIGINT UNSIGNED DEFAULT NULL COMMENT '修改人',
  `change_summary` VARCHAR(255) DEFAULT NULL COMMENT '修改摘要',
  `before_snapshot` JSON DEFAULT NULL COMMENT '修改前快照',
  `after_snapshot` JSON DEFAULT NULL COMMENT '修改后快照',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '修改时间',
  PRIMARY KEY (`id`),
  KEY `idx_medical_record_history_record` (`medical_record_id`, `created_at`),
  KEY `idx_medical_record_history_user` (`changed_by`),
  CONSTRAINT `fk_medical_record_history_record` FOREIGN KEY (`medical_record_id`) REFERENCES `medical_record` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_medical_record_history_user` FOREIGN KEY (`changed_by`) REFERENCES `sys_user` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='病历修改留痕';

CREATE TABLE `medical_record_template` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '模板ID',
  `doctor_id` BIGINT UNSIGNED NOT NULL COMMENT '医生ID',
  `name` VARCHAR(128) NOT NULL COMMENT '模板名称',
  `content` JSON NOT NULL COMMENT '模板内容结构',
  `is_default` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否默认模板',
  `status` ENUM('active','disabled') NOT NULL DEFAULT 'active' COMMENT '状态',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_medical_record_template_doctor` (`doctor_id`, `status`),
  CONSTRAINT `fk_medical_record_template_doctor` FOREIGN KEY (`doctor_id`) REFERENCES `sys_user` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='医生个人病历模板';

CREATE TABLE `consultation_similar_case` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '相似病例快照ID',
  `consultation_id` BIGINT UNSIGNED NOT NULL COMMENT '问诊ID',
  `case_id` BIGINT UNSIGNED NOT NULL COMMENT '病例ID',
  `similarity_score` DECIMAL(5,2) NOT NULL COMMENT '相似度百分比',
  `rank_no` TINYINT UNSIGNED NOT NULL COMMENT '推荐排名',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '生成时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_consultation_similar_case` (`consultation_id`, `case_id`),
  KEY `idx_similar_case_case` (`case_id`),
  CONSTRAINT `chk_similarity_score` CHECK (`similarity_score` >= 0 AND `similarity_score` <= 100),
  CONSTRAINT `fk_similar_consultation` FOREIGN KEY (`consultation_id`) REFERENCES `consultation` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_similar_case` FOREIGN KEY (`case_id`) REFERENCES `case_library` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='问诊相似病例推荐快照';

-- ============================================================
-- 5. AI 模型网关与监控
-- ============================================================

CREATE TABLE `prompt_template` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '模板ID',
  `task_type` VARCHAR(64) NOT NULL COMMENT 'AI任务类型',
  `version` INT NOT NULL COMMENT '版本号',
  `name` VARCHAR(128) NOT NULL COMMENT '模板名称',
  `system_prompt` TEXT NOT NULL COMMENT '系统提示词',
  `user_prompt_template` TEXT NOT NULL COMMENT '用户提示词模板',
  `status` ENUM('active','inactive') NOT NULL DEFAULT 'active' COMMENT '启用状态',
  `created_by` BIGINT UNSIGNED DEFAULT NULL COMMENT '创建人',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_prompt_task_version` (`task_type`, `version`),
  KEY `idx_prompt_task_status` (`task_type`, `status`),
  KEY `idx_prompt_creator` (`created_by`),
  CONSTRAINT `fk_prompt_creator` FOREIGN KEY (`created_by`) REFERENCES `sys_user` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='提示词模板，支持版本化';

CREATE TABLE `model_config` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '模型配置ID',
  `provider` VARCHAR(64) NOT NULL COMMENT '供应商/网关',
  `model_name` VARCHAR(128) NOT NULL COMMENT '模型名称',
  `is_default` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否默认模型',
  `timeout_ms` INT NOT NULL DEFAULT 15000 COMMENT '超时时间（毫秒）',
  `temperature` DECIMAL(3,2) NOT NULL DEFAULT 0.40 COMMENT '温度',
  `max_tokens` INT NOT NULL DEFAULT 1200 COMMENT '最大输出Token',
  `fail_rate_threshold` DECIMAL(5,2) NOT NULL DEFAULT 3.00 COMMENT '失败率告警阈值（百分比）',
  `latency_threshold_ms` INT NOT NULL DEFAULT 5000 COMMENT '耗时告警阈值（毫秒）',
  `status` ENUM('active','disabled') NOT NULL DEFAULT 'active' COMMENT '状态',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_model_provider_name` (`provider`, `model_name`),
  KEY `idx_model_config_status` (`status`, `is_default`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='模型网关配置';

CREATE TABLE `model_call_log` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '调用记录ID',
  `scene` VARCHAR(64) NOT NULL COMMENT '业务场景',
  `task_type` VARCHAR(64) NOT NULL COMMENT 'AI任务类型',
  `model_config_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '模型配置',
  `prompt_template_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '提示词模板',
  `started_at` DATETIME(3) NOT NULL COMMENT '开始时间',
  `finished_at` DATETIME(3) DEFAULT NULL COMMENT '结束时间',
  `latency_ms` INT NOT NULL DEFAULT 0 COMMENT '端到端耗时（毫秒）',
  `status` ENUM('success','failed','degraded') NOT NULL COMMENT '调用状态',
  `degraded` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否降级',
  `prompt_tokens` INT NOT NULL DEFAULT 0 COMMENT '输入Token',
  `completion_tokens` INT NOT NULL DEFAULT 0 COMMENT '输出Token',
  `total_tokens` INT NOT NULL DEFAULT 0 COMMENT '总Token',
  `biz_type` VARCHAR(64) DEFAULT NULL COMMENT '业务类型',
  `biz_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '业务单据ID',
  `input_digest` VARCHAR(512) DEFAULT NULL COMMENT '脱敏输入摘要',
  `output_digest` VARCHAR(512) DEFAULT NULL COMMENT '脱敏输出摘要',
  `error_message` VARCHAR(512) DEFAULT NULL COMMENT '错误信息',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_model_call_scene_time` (`scene`, `started_at`),
  KEY `idx_model_call_task_time` (`task_type`, `started_at`),
  KEY `idx_model_call_degraded_time` (`degraded`, `started_at`),
  KEY `idx_model_call_biz` (`biz_type`, `biz_id`),
  KEY `idx_model_call_model` (`model_config_id`),
  KEY `idx_model_call_prompt` (`prompt_template_id`),
  CONSTRAINT `chk_model_call_latency` CHECK (`latency_ms` >= 0),
  CONSTRAINT `chk_model_call_tokens` CHECK (`total_tokens` >= 0),
  CONSTRAINT `fk_model_call_config` FOREIGN KEY (`model_config_id`) REFERENCES `model_config` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_model_call_prompt` FOREIGN KEY (`prompt_template_id`) REFERENCES `prompt_template` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='模型调用记录，监控与看板唯一口径';

CREATE TABLE `quality_review` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '评分ID',
  `call_log_id` BIGINT UNSIGNED NOT NULL COMMENT '调用记录ID',
  `score` TINYINT UNSIGNED NOT NULL COMMENT '人工评分1-5',
  `review_comment` VARCHAR(512) DEFAULT NULL COMMENT '评语',
  `reviewer_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '评分人',
  `reviewed_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '评分时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_quality_review_call` (`call_log_id`),
  KEY `idx_quality_review_reviewer` (`reviewer_id`, `reviewed_at`),
  CONSTRAINT `chk_quality_score` CHECK (`score` BETWEEN 1 AND 5),
  CONSTRAINT `fk_quality_review_call` FOREIGN KEY (`call_log_id`) REFERENCES `model_call_log` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_quality_review_reviewer` FOREIGN KEY (`reviewer_id`) REFERENCES `sys_user` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='模型回答质量抽样评分';

CREATE TABLE `bad_case` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '坏例ID',
  `call_log_id` BIGINT UNSIGNED NOT NULL COMMENT '调用记录ID',
  `scene` VARCHAR(64) NOT NULL COMMENT '业务场景',
  `issue` VARCHAR(512) NOT NULL COMMENT '问题描述',
  `status` ENUM('open','resolved') NOT NULL DEFAULT 'open' COMMENT '处理状态',
  `created_by` BIGINT UNSIGNED DEFAULT NULL COMMENT '标记人',
  `handled_by` BIGINT UNSIGNED DEFAULT NULL COMMENT '处理人',
  `handled_at` DATETIME(3) DEFAULT NULL COMMENT '处理时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_bad_case_status_time` (`status`, `created_at`),
  KEY `idx_bad_case_call` (`call_log_id`),
  KEY `idx_bad_case_handler` (`handled_by`),
  CONSTRAINT `fk_bad_case_call` FOREIGN KEY (`call_log_id`) REFERENCES `model_call_log` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_bad_case_creator` FOREIGN KEY (`created_by`) REFERENCES `sys_user` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_bad_case_handler` FOREIGN KEY (`handled_by`) REFERENCES `sys_user` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='模型低质量回答坏例库';

CREATE TABLE `health_consultation` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '健康咨询ID',
  `patient_id` BIGINT UNSIGNED NOT NULL COMMENT '患者ID',
  `consultation_type` ENUM('disease','medication','report') NOT NULL COMMENT '咨询类型',
  `question` TEXT NOT NULL COMMENT '问题',
  `answer` MEDIUMTEXT DEFAULT NULL COMMENT '回答',
  `source_type` ENUM('knowledge','ai','fallback') NOT NULL DEFAULT 'ai' COMMENT '回答来源',
  `knowledge_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '命中的知识条目',
  `report_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '关联检查报告',
  `model_call_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '关联模型调用记录',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_health_consult_patient_time` (`patient_id`, `created_at`),
  KEY `idx_health_consult_type` (`consultation_type`, `created_at`),
  KEY `idx_health_consult_knowledge` (`knowledge_id`),
  KEY `idx_health_consult_report` (`report_id`),
  KEY `idx_health_consult_model_call` (`model_call_id`),
  CONSTRAINT `fk_health_consult_patient` FOREIGN KEY (`patient_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_health_consult_knowledge` FOREIGN KEY (`knowledge_id`) REFERENCES `knowledge_item` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_health_consult_report` FOREIGN KEY (`report_id`) REFERENCES `report` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_health_consult_model_call` FOREIGN KEY (`model_call_id`) REFERENCES `model_call_log` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='健康咨询记录，不进入医生工作台';

-- ============================================================
-- 6. 收藏与通知
-- ============================================================

CREATE TABLE `favorite` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '收藏ID',
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
  `target_type` ENUM('knowledge','health_consultation','medical_record') NOT NULL COMMENT '收藏对象类型',
  `target_id` BIGINT UNSIGNED NOT NULL COMMENT '收藏对象ID，多态引用由应用层保证',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '收藏时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_favorite_user_target` (`user_id`, `target_type`, `target_id`),
  KEY `idx_favorite_target` (`target_type`, `target_id`),
  CONSTRAINT `fk_favorite_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='收藏记录，多态目标不建外键';

CREATE TABLE `notification` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '通知ID',
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '接收人',
  `type` ENUM('doctor_reply','audit_result','system') NOT NULL COMMENT '通知类型',
  `title` VARCHAR(128) NOT NULL COMMENT '标题',
  `content` VARCHAR(512) NOT NULL COMMENT '内容',
  `related_type` VARCHAR(64) DEFAULT NULL COMMENT '关联对象类型',
  `related_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '关联对象ID',
  `is_read` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否已读',
  `read_at` DATETIME(3) DEFAULT NULL COMMENT '已读时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_notification_user_read_time` (`user_id`, `is_read`, `created_at`),
  KEY `idx_notification_related` (`related_type`, `related_id`),
  CONSTRAINT `fk_notification_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='站内通知';

-- ============================================================
-- 完成
-- ============================================================
