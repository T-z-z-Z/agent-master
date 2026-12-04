# 澄明医疗 · 数据库设计文档

| 项目 | 内容 |
| --- | --- |
| 数据库 | MySQL 8.0+ |
| 数据库名 | `chengming_med` |
| 字符集 / 排序规则 | `utf8mb4` / `utf8mb4_0900_ai_ci` |
| 存储引擎 | InnoDB |
| 文档版本 | v0.1（初稿） |
| 编写日期 | 2026-12-04 |
| 文档状态 | 待评审 |
| 关联文档 | `docs/prd/PROJECT_PRD.md`、`docs/design/plans/*.md` |
| 建表脚本 | `docs/design/db/script.sql` |
| 初始化脚本 | `docs/design/db/init_data.sql` |

---

## 1. 设计目标与范围

### 1.1 目标

1. 支撑患者端、医生端、管理端的完整演示闭环：问诊、复核、病历、档案、知识库、模型监控。
2. 保证问诊单状态、知识库状态、病历唯一性等关键业务规则在数据库层有约束或明确的数据结构。
3. 为 AI 混合模式（真实模型 + 降级）提供可观测的调用记录、质量评分与坏例管理。
4. 为演示环境提供可重复执行、数据量充足、全部虚构的初始化数据。
5. 结构清晰、命名一致，便于后续 Spring Boot + MyBatis/JPA 实现。

### 1.2 范围

**包含：**

- 账号、角色、权限、会话、审计日志。
- 患者资料、医生资料、科室。
- 问诊单、对话消息、症状槽位、状态流转。
- 健康咨询、健康指标、检查报告、病历、病历模板与修改留痕。
- 知识分类、知识内容、检索切分块、相似病例库。
- 提示词模板、模型配置、调用记录、质量评分、坏例。
- 收藏、站内通知、系统配置、演示数据初始化状态。

**不包含（与 PRD 非目标一致）：**

- 预约挂号、在线支付、处方流转、医保结算。
- 真实医院信息系统对接、真实医师资质核验、电子签名。
- 真实患者隐私数据、医疗合规认证。
- 向量数据库与真实 RAG 索引（演示阶段使用 MySQL FULLTEXT + ngram）。

---

## 2. 技术决策

| 决策 | 选择 | 理由 |
| --- | --- | --- |
| 数据库版本 | MySQL 8.0+ | 需要 CHECK 约束、递归 CTE、JSON、FULLTEXT ngram |
| 存储引擎 | InnoDB | 事务、行锁、外键支持 |
| 主键 | `BIGINT UNSIGNED AUTO_INCREMENT` | 单库演示规模足够，索引效率稳定 |
| 会话主键 | `CHAR(36)` UUID | 便于跨端传递与撤销，避免自增泄露 |
| 时间字段 | `DATETIME(3)` | 毫秒级耗时与状态时间；按本地时区解释 |
| 枚举 | `ENUM` | 演示项目状态集合固定，查询与约束直观 |
| 布尔 | `TINYINT(1)` | MySQL 习惯用法 |
| 软删除 | `status` + `deleted_at` | 保留病历、知识、文件与审计链 |
| 权限模型 | 粗粒度 `role_type` + RBAC 表 | 三端路由快速判断，管理员角色可细分 |
| 检索 | FULLTEXT + ngram | 演示阶段支持中文知识检索，无需额外中间件 |
| 多态收藏 | `target_type` + `target_id`，不建外键 | 收藏对象跨知识、咨询、病历，应用层保证完整性 |
| 演示数据 | 固定 ID + 幂等脚本 | 便于前后端联调与截图复现 |

### 2.1 命名约定

- 表名：小写下划线，按域使用前缀：`sys_` 系统、`knowledge_` 知识、`medical_record` 病历、`model_` 模型。
- 字段名：小写下划线；外键统一 `xxx_id`。
- 主键统一 `id`；业务编号使用 `xxx_no`（如 `consultation_no`、`case_no`）。
- 索引：`idx_表_字段`；唯一索引 `uk_表_字段`；外键 `fk_表_字段`；全文索引 `ft_表_用途`。
- 所有表和关键字段带中文 `COMMENT`，作为文档与代码生成的单一来源。

### 2.2 时间与时区

- 所有业务时间使用 `DATETIME(3)`，按应用配置的本地时区写入与展示。
- 统计类查询（今日、7 天、30 天）由应用层传入时间范围，数据库不存冗余统计表。
- `created_at` / `updated_at` 自动维护；业务状态时间（提交、接诊、完成、关闭）显式写入。

---

## 3. 数据库总览

### 3.1 表清单

| 域 | 表 | 说明 |
| --- | --- | --- |
| 认证与权限 | `department` | 科室字典 |
| 认证与权限 | `sys_user` | 三端统一账号 |
| 认证与权限 | `sys_role` | 角色 |
| 认证与权限 | `sys_permission` | 权限点 |
| 认证与权限 | `sys_user_role` | 用户角色关系 |
| 认证与权限 | `sys_role_permission` | 角色权限关系 |
| 认证与权限 | `sys_user_session` | 登录会话 |
| 认证与权限 | `sys_audit_log` | 全平台审计日志 |
| 认证与权限 | `system_config` | 业务参数配置 |
| 认证与权限 | `demo_seed_state` | 演示数据初始化状态 |
| 患者与医生 | `file_asset` | 上传文件元数据 |
| 患者与医生 | `patient_profile` | 患者资料与健康基础信息 |
| 患者与医生 | `doctor_profile` | 医生资料与科室绑定 |
| 知识与病例 | `knowledge_category` | 知识分类 |
| 知识与病例 | `knowledge_item` | 知识内容 |
| 知识与病例 | `knowledge_chunk` | 知识检索切分块 |
| 知识与病例 | `case_library` | 相似病例演示库 |
| 问诊与病历 | `consultation` | 问诊单核心实体 |
| 问诊与病历 | `consultation_message` | 问诊对话消息 |
| 问诊与病历 | `consultation_symptom` | 结构化症状槽位 |
| 问诊与病历 | `consultation_status_log` | 问诊状态流转日志 |
| 问诊与病历 | `health_consultation` | 健康咨询记录 |
| 问诊与病历 | `health_record` | 健康指标记录 |
| 问诊与病历 | `report` | 检查报告唯一存储 |
| 问诊与病历 | `medical_record` | 病历，一问诊一份 |
| 问诊与病历 | `medical_record_history` | 病历修改留痕 |
| 问诊与病历 | `medical_record_template` | 医生个人病历模板 |
| 问诊与病历 | `consultation_similar_case` | 相似病例推荐快照 |
| AI 与监控 | `prompt_template` | 提示词模板版本 |
| AI 与监控 | `model_config` | 模型网关配置 |
| AI 与监控 | `model_call_log` | 模型调用记录 |
| AI 与监控 | `quality_review` | 质量抽样评分 |
| AI 与监控 | `bad_case` | 低质量回答坏例 |
| 互动 | `favorite` | 收藏记录 |
| 互动 | `notification` | 站内通知 |

共 35 张表。

### 3.2 核心关系

- 一个账号对应一个患者资料或医生资料；管理员只有账号。
- 一个科室对应多名医生；一个问诊单归属一个最终科室，可记录 AI 建议科室。
- 一个问诊单对应多条消息、一个症状槽位、多条状态日志、最多一份病历。
- 一份病历对应多条修改留痕；一个医生对应多个个人模板。
- 一个患者对应多条健康记录、健康咨询、检查报告、收藏与通知。
- 一个知识分类对应多条知识内容；一条知识内容对应多个检索切分块。
- 一条模型调用对应最多一条质量评分，可对应多条坏例记录。
- 一张问诊单可生成多条相似病例推荐快照。

---

## 4. 实体关系图

```mermaid
erDiagram
    department ||--o{ doctor_profile : "科室"
    sys_user ||--o| patient_profile : "患者资料"
    sys_user ||--o| doctor_profile : "医生资料"
    sys_user ||--o{ sys_user_role : "角色"
    sys_role ||--o{ sys_user_role : "角色"
    sys_role ||--o{ sys_role_permission : "权限"
    sys_permission ||--o{ sys_role_permission : "权限"
    sys_user ||--o{ sys_user_session : "会话"
    sys_user ||--o{ consultation : "患者问诊"
    sys_user ||--o{ consultation : "医生接诊"
    department ||--o{ consultation : "科室"
    consultation ||--o{ consultation_message : "消息"
    consultation ||--o| consultation_symptom : "症状"
    consultation ||--o{ consultation_status_log : "状态"
    consultation ||--o| medical_record : "病历"
    consultation ||--o{ consultation_similar_case : "相似推荐"
    case_library ||--o{ consultation_similar_case : "病例"
    sys_user ||--o{ health_record : "健康指标"
    sys_user ||--o{ health_consultation : "健康咨询"
    knowledge_item ||--o{ health_consultation : "知识来源"
    file_asset ||--o{ report : "报告文件"
    sys_user ||--o{ report : "患者报告"
    knowledge_category ||--o{ knowledge_item : "分类"
    knowledge_item ||--o{ knowledge_chunk : "切分"
    prompt_template ||--o{ model_call_log : "提示词"
    model_config ||--o{ model_call_log : "模型"
    model_call_log ||--o| quality_review : "评分"
    model_call_log ||--o{ bad_case : "坏例"
    sys_user ||--o{ notification : "通知"
    sys_user ||--o{ favorite : "收藏"
```

---

## 5. 表结构字典

> 以下表结构由 `script.sql` 在 MySQL 8.0 中实际执行后，从 `information_schema` 自动生成，字段、类型、可空性、默认值、键与注释均与数据库一致。

### 5.1 认证与权限

#### 5.1.1 `department` — 科室字典

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 科室ID |
| `code` | `varchar(32)` | 否 | `-` | UK | 科室编码，如 respiratory |
| `name` | `varchar(64)` | 否 | `-` | UK | 科室名称 |
| `description` | `varchar(255)` | 是 | `-` | - | 科室说明 |
| `sort_order` | `int` | 否 | `0` | - | 排序值 |
| `status` | `enum('active','disabled')` | 否 | `active` | IDX | 状态 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 创建时间 |
| `updated_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | ON UPDATE | 更新时间 |

#### 5.1.2 `sys_user` — 三端统一账号表

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 用户ID |
| `username` | `varchar(64)` | 否 | `-` | UK | 登录账号 |
| `password_hash` | `varchar(255)` | 否 | `-` | - | 密码哈希，演示账号统一为 demo1234 |
| `role_type` | `enum('patient','doctor','admin')` | 否 | `-` | IDX | 粗粒度角色类型，用于端路由与资料表归属 |
| `display_name` | `varchar(64)` | 否 | `-` | - | 列表展示名称 |
| `phone` | `varchar(20)` | 是 | `-` | UK | 手机号，演示数据为虚构号码 |
| `email` | `varchar(128)` | 是 | `-` | - | 邮箱 |
| `status` | `enum('active','disabled','deleted')` | 否 | `active` | - | 账号状态 |
| `last_login_at` | `datetime(3)` | 是 | `-` | - | 最后登录时间 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | IDX | 创建时间 |
| `updated_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | ON UPDATE | 更新时间 |
| `deleted_at` | `datetime(3)` | 是 | `-` | - | 注销时间 |

#### 5.1.3 `sys_role` — 角色表

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 角色ID |
| `code` | `varchar(64)` | 否 | `-` | UK | 角色编码 |
| `name` | `varchar(64)` | 否 | `-` | - | 角色名称 |
| `description` | `varchar(255)` | 是 | `-` | - | 角色说明 |
| `is_system` | `tinyint(1)` | 否 | `0` | - | 是否为系统内置角色 |
| `status` | `enum('active','disabled')` | 否 | `active` | - | 状态 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 创建时间 |
| `updated_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | ON UPDATE | 更新时间 |

#### 5.1.4 `sys_permission` — 权限点表

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 权限ID |
| `code` | `varchar(128)` | 否 | `-` | UK | 权限编码，如 admin.knowledge.manage |
| `name` | `varchar(64)` | 否 | `-` | - | 权限名称 |
| `resource` | `varchar(64)` | 否 | `-` | IDX | 资源对象 |
| `action_name` | `varchar(64)` | 否 | `-` | - | 操作动作 |
| `description` | `varchar(255)` | 是 | `-` | - | 权限说明 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 创建时间 |

#### 5.1.5 `sys_user_role` — 用户角色关系表

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `user_id` | `bigint unsigned` | 否 | `-` | PK; FK→sys_user.id | 用户ID |
| `role_id` | `bigint unsigned` | 否 | `-` | PK; FK→sys_role.id | 角色ID |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 绑定时间 |

#### 5.1.6 `sys_role_permission` — 角色权限关系表

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `role_id` | `bigint unsigned` | 否 | `-` | PK; FK→sys_role.id | 角色ID |
| `permission_id` | `bigint unsigned` | 否 | `-` | PK; FK→sys_permission.id | 权限ID |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 绑定时间 |

#### 5.1.7 `sys_user_session` — 登录会话表

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `char(36)` | 否 | `-` | PK | 会话ID（UUID） |
| `user_id` | `bigint unsigned` | 否 | `-` | FK→sys_user.id | 用户ID |
| `token_hash` | `char(64)` | 否 | `-` | UK | 会话凭证哈希，禁止保存明文令牌 |
| `issued_at` | `datetime(3)` | 否 | `-` | - | 签发时间 |
| `expires_at` | `datetime(3)` | 否 | `-` | - | 过期时间 |
| `revoked_at` | `datetime(3)` | 是 | `-` | - | 失效时间 |
| `revoked_reason` | `varchar(64)` | 是 | `-` | - | 失效原因，如 logout/disabled/password_changed |
| `ip` | `varchar(45)` | 是 | `-` | - | 登录IP |
| `user_agent` | `varchar(255)` | 是 | `-` | - | 客户端信息 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 创建时间 |

#### 5.1.8 `sys_audit_log` — 全平台唯一审计日志

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 日志ID |
| `actor_id` | `bigint unsigned` | 是 | `-` | FK→sys_user.id | 操作人ID，系统操作为空 |
| `actor_name` | `varchar(64)` | 否 | `-` | - | 操作人名称快照 |
| `action` | `varchar(64)` | 否 | `-` | IDX | 动作编码 |
| `target_type` | `varchar(64)` | 否 | `-` | - | 对象类型 |
| `target_id` | `bigint unsigned` | 是 | `-` | - | 对象ID |
| `before_summary` | `json` | 是 | `-` | - | 变更前摘要 |
| `after_summary` | `json` | 是 | `-` | - | 变更后摘要 |
| `result_status` | `enum('success','failure')` | 否 | `success` | - | 操作结果 |
| `ip` | `varchar(45)` | 是 | `-` | - | 操作IP |
| `user_agent` | `varchar(255)` | 是 | `-` | - | 客户端信息 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 操作时间 |

#### 5.1.9 `system_config` — 系统参数配置

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 配置ID |
| `config_group` | `varchar(64)` | 否 | `-` | IDX | 配置分组 |
| `config_key` | `varchar(128)` | 否 | `-` | UK | 配置键 |
| `config_value` | `text` | 否 | `-` | - | 配置值 |
| `value_type` | `enum('string','int','decimal','boolean','json')` | 否 | `string` | - | 值类型 |
| `description` | `varchar(255)` | 是 | `-` | - | 配置说明 |
| `updated_by` | `bigint unsigned` | 是 | `-` | FK→sys_user.id | 最后修改人 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 创建时间 |
| `updated_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | ON UPDATE | 更新时间 |

#### 5.1.10 `demo_seed_state` — 演示数据初始化状态

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 种子记录ID |
| `seed_key` | `varchar(64)` | 否 | `-` | UK | 种子批次标识 |
| `seed_version` | `int` | 否 | `-` | - | 种子版本 |
| `status` | `enum('pending','running','completed','failed')` | 否 | `pending` | - | 执行状态 |
| `seeded_at` | `datetime(3)` | 是 | `-` | - | 完成时间 |
| `detail` | `json` | 是 | `-` | - | 生成数量与结果摘要 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 创建时间 |
| `updated_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | ON UPDATE | 更新时间 |

### 5.2 患者与医生

#### 5.2.1 `file_asset` — 上传文件元数据

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 文件ID |
| `uploader_id` | `bigint unsigned` | 是 | `-` | FK→sys_user.id | 上传人 |
| `original_name` | `varchar(255)` | 否 | `-` | - | 原始文件名 |
| `storage_key` | `varchar(512)` | 否 | `-` | UK | 存储键，不直接暴露真实路径 |
| `mime_type` | `varchar(128)` | 否 | `-` | - | MIME 类型 |
| `file_size` | `bigint unsigned` | 否 | `0` | - | 文件大小（字节） |
| `sha256` | `char(64)` | 是 | `-` | - | 文件摘要 |
| `purpose` | `enum('report','knowledge','avatar','other')` | 否 | `other` | IDX | 文件用途 |
| `status` | `enum('active','deleted')` | 否 | `active` | - | 状态 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 上传时间 |
| `deleted_at` | `datetime(3)` | 是 | `-` | - | 删除时间 |

#### 5.2.2 `patient_profile` — 患者资料与健康基础信息

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `user_id` | `bigint unsigned` | 否 | `-` | PK; FK→sys_user.id | 患者账号ID |
| `nickname` | `varchar(64)` | 否 | `-` | IDX | 昵称 |
| `gender` | `enum('female','male','other','unknown')` | 否 | `unknown` | - | 性别 |
| `birth_date` | `date` | 是 | `-` | - | 出生日期，年龄由应用层计算 |
| `height_cm` | `decimal(5,1)` | 是 | `-` | - | 身高（厘米） |
| `weight_kg` | `decimal(5,1)` | 是 | `-` | - | 体重（千克） |
| `allergy_history` | `text` | 是 | `-` | - | 过敏史 |
| `past_medical_history` | `text` | 是 | `-` | - | 既往病史 |
| `avatar_file_id` | `bigint unsigned` | 是 | `-` | FK→file_asset.id | 头像文件 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 创建时间 |
| `updated_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | ON UPDATE | 更新时间 |

#### 5.2.3 `doctor_profile` — 医生资料与科室绑定

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `user_id` | `bigint unsigned` | 否 | `-` | PK; FK→sys_user.id | 医生账号ID |
| `department_id` | `bigint unsigned` | 否 | `-` | FK→department.id | 所属科室 |
| `real_name` | `varchar(64)` | 否 | `-` | - | 医生姓名 |
| `title` | `varchar(64)` | 否 | `-` | - | 职称 |
| `introduction` | `text` | 是 | `-` | - | 个人简介 |
| `avatar_file_id` | `bigint unsigned` | 是 | `-` | FK→file_asset.id | 头像文件 |
| `work_status` | `enum('online','offline')` | 否 | `online` | - | 接诊状态 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 创建时间 |
| `updated_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | ON UPDATE | 更新时间 |

### 5.3 知识与病例

#### 5.3.1 `knowledge_category` — 知识分类

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 分类ID |
| `name` | `varchar(64)` | 否 | `-` | UK | 分类名称 |
| `sort_order` | `int` | 否 | `0` | - | 排序值 |
| `status` | `enum('active','disabled')` | 否 | `active` | - | 状态 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 创建时间 |
| `updated_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | ON UPDATE | 更新时间 |

#### 5.3.2 `knowledge_item` — 知识内容，只有 published 可被检索

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 知识ID |
| `title` | `varchar(255)` | 否 | `-` | IDX | 标题 |
| `category_id` | `bigint unsigned` | 否 | `-` | FK→knowledge_category.id | 分类ID |
| `summary` | `varchar(512)` | 是 | `-` | - | 摘要 |
| `content` | `mediumtext` | 否 | `-` | - | 正文 |
| `keywords` | `json` | 是 | `-` | - | 关键词数组 |
| `source` | `varchar(255)` | 是 | `-` | - | 来源说明 |
| `status` | `enum('pending','published','rejected','offline','deleted')` | 否 | `pending` | IDX | 状态 |
| `file_id` | `bigint unsigned` | 是 | `-` | FK→file_asset.id | 原始文档 |
| `uploaded_by` | `bigint unsigned` | 是 | `-` | FK→sys_user.id | 上传人 |
| `reviewed_by` | `bigint unsigned` | 是 | `-` | FK→sys_user.id | 审核人 |
| `review_reason` | `varchar(512)` | 是 | `-` | - | 驳回原因 |
| `published_at` | `datetime(3)` | 是 | `-` | IDX | 发布时间 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 创建时间 |
| `updated_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | ON UPDATE | 更新时间 |
| `deleted_at` | `datetime(3)` | 是 | `-` | - | 软删除时间 |

#### 5.3.3 `knowledge_chunk` — 知识检索切分块

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 切分块ID |
| `knowledge_id` | `bigint unsigned` | 否 | `-` | FK→knowledge_item.id | 知识ID |
| `chunk_index` | `int` | 否 | `-` | - | 块序号，从0开始 |
| `content` | `text` | 否 | `-` | IDX | 切分内容 |
| `token_count` | `int` | 否 | `0` | - | 估算Token数 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 创建时间 |

#### 5.3.4 `case_library` — 相似病例演示库

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 病例ID |
| `case_no` | `varchar(32)` | 否 | `-` | UK | 病例编号 |
| `department_id` | `bigint unsigned` | 否 | `-` | FK→department.id | 所属科室 |
| `patient_age` | `tinyint unsigned` | 否 | `-` | - | 患者年龄 |
| `patient_gender` | `enum('female','male','other','unknown')` | 否 | `unknown` | - | 患者性别 |
| `chief_complaint` | `varchar(255)` | 否 | `-` | IDX | 主诉 |
| `key_symptoms` | `text` | 否 | `-` | - | 关键症状 |
| `diagnosis` | `varchar(255)` | 否 | `-` | IDX | 诊断结论 |
| `summary` | `text` | 是 | `-` | - | 病例摘要 |
| `status` | `enum('active','disabled')` | 否 | `active` | - | 状态 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 创建时间 |
| `updated_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | ON UPDATE | 更新时间 |

### 5.4 问诊与病历

#### 5.4.1 `consultation` — 问诊单核心业务实体

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 问诊ID |
| `consultation_no` | `varchar(32)` | 否 | `-` | UK | 问诊单号，如 C-2041 |
| `patient_id` | `bigint unsigned` | 否 | `-` | FK→sys_user.id | 患者ID |
| `department_id` | `bigint unsigned` | 是 | `-` | FK→department.id | 最终接诊科室，提交复核后写入 |
| `suggested_department_id` | `bigint unsigned` | 是 | `-` | FK→department.id | AI建议科室 |
| `doctor_id` | `bigint unsigned` | 是 | `-` | FK→sys_user.id | 接诊医生 |
| `status` | `enum('draft','in_progress','pending','processing','completed','closed')` | 否 | `draft` | - | 问诊单状态 |
| `risk_level` | `enum('low','medium','high')` | 否 | `low` | IDX | 风险等级 |
| `chief_complaint` | `varchar(255)` | 是 | `-` | - | 主诉 |
| `symptom_summary` | `text` | 是 | `-` | - | 症状摘要 |
| `ai_analysis` | `text` | 是 | `-` | - | AI 分析 |
| `ai_advice` | `text` | 是 | `-` | - | AI 就诊建议 |
| `urgency` | `varchar(64)` | 是 | `-` | - | 紧急程度 |
| `symptom_category` | `varchar(64)` | 是 | `-` | - | 统一症状分类，供看板统计 |
| `close_reason` | `varchar(255)` | 是 | `-` | - | 关闭原因 |
| `submitted_at` | `datetime(3)` | 是 | `-` | - | 提交复核时间 |
| `accepted_at` | `datetime(3)` | 是 | `-` | - | 医生接诊时间 |
| `completed_at` | `datetime(3)` | 是 | `-` | - | 完成时间 |
| `closed_at` | `datetime(3)` | 是 | `-` | - | 关闭时间 |
| `version` | `int` | 否 | `1` | - | 乐观锁版本号 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 创建时间 |
| `updated_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | ON UPDATE | 更新时间 |

#### 5.4.2 `consultation_message` — 问诊对话消息

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 消息ID |
| `consultation_id` | `bigint unsigned` | 否 | `-` | FK→consultation.id | 问诊ID |
| `sender_type` | `enum('patient','ai','doctor','system')` | 否 | `-` | - | 发送方类型 |
| `sender_id` | `bigint unsigned` | 是 | `-` | - | 发送人ID，AI/系统为空 |
| `message_type` | `enum('text','summary','system')` | 否 | `text` | - | 消息类型 |
| `content` | `text` | 否 | `-` | - | 消息内容 |
| `sequence_no` | `int` | 否 | `-` | - | 问诊内顺序号 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 发送时间 |

#### 5.4.3 `consultation_symptom` — 结构化症状槽位，一问诊一行

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `consultation_id` | `bigint unsigned` | 否 | `-` | PK; FK→consultation.id | 问诊ID |
| `chief_complaint` | `varchar(255)` | 是 | `-` | - | 主诉 |
| `duration_text` | `varchar(64)` | 是 | `-` | - | 持续时间 |
| `severity` | `enum('mild','moderate','severe')` | 是 | `-` | - | 严重程度 |
| `temperature_c` | `decimal(3,1)` | 是 | `-` | - | 体温（摄氏度） |
| `accompanying_symptoms` | `text` | 是 | `-` | - | 伴随症状 |
| `past_history` | `text` | 是 | `-` | - | 既往史 |
| `allergy_history` | `text` | 是 | `-` | - | 过敏史 |
| `medication_history` | `text` | 是 | `-` | - | 用药情况 |
| `symptom_category` | `varchar(64)` | 是 | `-` | - | 统一症状分类 |
| `slot_status` | `json` | 是 | `-` | - | 槽位完成情况 |
| `updated_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | ON UPDATE | 更新时间 |

#### 5.4.4 `consultation_status_log` — 问诊状态流转日志

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 日志ID |
| `consultation_id` | `bigint unsigned` | 否 | `-` | FK→consultation.id | 问诊ID |
| `from_status` | `varchar(32)` | 是 | `-` | - | 原状态 |
| `to_status` | `varchar(32)` | 否 | `-` | - | 新状态 |
| `operator_id` | `bigint unsigned` | 是 | `-` | FK→sys_user.id | 操作人 |
| `operator_name` | `varchar(64)` | 是 | `-` | - | 操作人名称快照 |
| `reason` | `varchar(255)` | 是 | `-` | - | 操作原因 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 操作时间 |

#### 5.4.5 `health_consultation` — 健康咨询记录，不进入医生工作台

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 健康咨询ID |
| `patient_id` | `bigint unsigned` | 否 | `-` | FK→sys_user.id | 患者ID |
| `consultation_type` | `enum('disease','medication','report')` | 否 | `-` | IDX | 咨询类型 |
| `question` | `text` | 否 | `-` | - | 问题 |
| `answer` | `mediumtext` | 是 | `-` | - | 回答 |
| `source_type` | `enum('knowledge','ai','fallback')` | 否 | `ai` | - | 回答来源 |
| `knowledge_id` | `bigint unsigned` | 是 | `-` | FK→knowledge_item.id | 命中的知识条目 |
| `report_id` | `bigint unsigned` | 是 | `-` | FK→report.id | 关联检查报告 |
| `model_call_id` | `bigint unsigned` | 是 | `-` | FK→model_call_log.id | 关联模型调用记录 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 创建时间 |

#### 5.4.6 `health_record` — 患者健康指标记录

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 记录ID |
| `patient_id` | `bigint unsigned` | 否 | `-` | FK→sys_user.id | 患者ID |
| `metric_type` | `enum('blood_pressure','blood_glucose','weight','temperature','heart_rate','other')` | 否 | `-` | - | 指标类型 |
| `value_numeric` | `decimal(10,2)` | 否 | `-` | - | 主数值，血压为收缩压 |
| `value_secondary` | `decimal(10,2)` | 是 | `-` | - | 次数值，血压为舒张压 |
| `unit` | `varchar(20)` | 否 | `-` | - | 单位 |
| `measured_at` | `datetime(3)` | 否 | `-` | - | 测量时间 |
| `is_abnormal` | `tinyint(1)` | 否 | `0` | - | 是否异常 |
| `note` | `varchar(255)` | 是 | `-` | - | 备注 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 创建时间 |

#### 5.4.7 `report` — 检查报告，报告实体的唯一存储方

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 报告ID |
| `patient_id` | `bigint unsigned` | 否 | `-` | FK→sys_user.id | 患者ID |
| `file_id` | `bigint unsigned` | 否 | `-` | FK→file_asset.id | 报告文件 |
| `report_type` | `varchar(64)` | 否 | `-` | - | 报告类型，如血常规/胸片 |
| `hospital` | `varchar(128)` | 是 | `-` | - | 出具医院 |
| `report_date` | `date` | 是 | `-` | - | 报告日期 |
| `interpretation` | `mediumtext` | 是 | `-` | - | 解读结果，由健康咨询写入 |
| `interpreted_at` | `datetime(3)` | 是 | `-` | - | 解读时间 |
| `interpreted_by` | `bigint unsigned` | 是 | `-` | FK→sys_user.id | 解读人 |
| `status` | `enum('uploaded','interpreted','deleted')` | 否 | `uploaded` | - | 状态 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 创建时间 |
| `updated_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | ON UPDATE | 更新时间 |
| `deleted_at` | `datetime(3)` | 是 | `-` | - | 软删除时间 |

#### 5.4.8 `medical_record` — 病历，一问诊唯一一份

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 病历ID |
| `consultation_id` | `bigint unsigned` | 否 | `-` | UK; FK→consultation.id | 问诊ID，一单一病历 |
| `patient_id` | `bigint unsigned` | 否 | `-` | FK→sys_user.id | 患者ID |
| `doctor_id` | `bigint unsigned` | 否 | `-` | FK→sys_user.id | 医生ID |
| `chief_complaint` | `text` | 否 | `-` | IDX | 主诉 |
| `present_illness` | `text` | 否 | `-` | - | 现病史 |
| `diagnosis_opinion` | `text` | 否 | `-` | - | 诊断意见 |
| `medical_advice` | `text` | 否 | `-` | - | 医嘱 |
| `status` | `enum('draft','published')` | 否 | `draft` | - | 状态 |
| `published_at` | `datetime(3)` | 是 | `-` | - | 发布时间 |
| `last_modified_by` | `bigint unsigned` | 是 | `-` | FK→sys_user.id | 最后修改人 |
| `version` | `int` | 否 | `1` | - | 乐观锁版本号 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 创建时间 |
| `updated_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | ON UPDATE | 更新时间 |

#### 5.4.9 `medical_record_history` — 病历修改留痕

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 修改记录ID |
| `medical_record_id` | `bigint unsigned` | 否 | `-` | FK→medical_record.id | 病历ID |
| `changed_by` | `bigint unsigned` | 是 | `-` | FK→sys_user.id | 修改人 |
| `change_summary` | `varchar(255)` | 是 | `-` | - | 修改摘要 |
| `before_snapshot` | `json` | 是 | `-` | - | 修改前快照 |
| `after_snapshot` | `json` | 是 | `-` | - | 修改后快照 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 修改时间 |

#### 5.4.10 `medical_record_template` — 医生个人病历模板

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 模板ID |
| `doctor_id` | `bigint unsigned` | 否 | `-` | FK→sys_user.id | 医生ID |
| `name` | `varchar(128)` | 否 | `-` | - | 模板名称 |
| `content` | `json` | 否 | `-` | - | 模板内容结构 |
| `is_default` | `tinyint(1)` | 否 | `0` | - | 是否默认模板 |
| `status` | `enum('active','disabled')` | 否 | `active` | - | 状态 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 创建时间 |
| `updated_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | ON UPDATE | 更新时间 |

#### 5.4.11 `consultation_similar_case` — 问诊相似病例推荐快照

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 相似病例快照ID |
| `consultation_id` | `bigint unsigned` | 否 | `-` | FK→consultation.id | 问诊ID |
| `case_id` | `bigint unsigned` | 否 | `-` | FK→case_library.id | 病例ID |
| `similarity_score` | `decimal(5,2)` | 否 | `-` | - | 相似度百分比 |
| `rank_no` | `tinyint unsigned` | 否 | `-` | - | 推荐排名 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 生成时间 |

### 5.5 AI 与监控

#### 5.5.1 `prompt_template` — 提示词模板，支持版本化

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 模板ID |
| `task_type` | `varchar(64)` | 否 | `-` | IDX | AI任务类型 |
| `version` | `int` | 否 | `-` | - | 版本号 |
| `name` | `varchar(128)` | 否 | `-` | - | 模板名称 |
| `system_prompt` | `text` | 否 | `-` | - | 系统提示词 |
| `user_prompt_template` | `text` | 否 | `-` | - | 用户提示词模板 |
| `status` | `enum('active','inactive')` | 否 | `active` | - | 启用状态 |
| `created_by` | `bigint unsigned` | 是 | `-` | FK→sys_user.id | 创建人 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 创建时间 |

#### 5.5.2 `model_config` — 模型网关配置

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 模型配置ID |
| `provider` | `varchar(64)` | 否 | `-` | IDX | 供应商/网关 |
| `model_name` | `varchar(128)` | 否 | `-` | - | 模型名称 |
| `is_default` | `tinyint(1)` | 否 | `0` | - | 是否默认模型 |
| `timeout_ms` | `int` | 否 | `15000` | - | 超时时间（毫秒） |
| `temperature` | `decimal(3,2)` | 否 | `0.40` | - | 温度 |
| `max_tokens` | `int` | 否 | `1200` | - | 最大输出Token |
| `fail_rate_threshold` | `decimal(5,2)` | 否 | `3.00` | - | 失败率告警阈值（百分比） |
| `latency_threshold_ms` | `int` | 否 | `5000` | - | 耗时告警阈值（毫秒） |
| `status` | `enum('active','disabled')` | 否 | `active` | IDX | 状态 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 创建时间 |
| `updated_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | ON UPDATE | 更新时间 |

#### 5.5.3 `model_call_log` — 模型调用记录，监控与看板唯一口径

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 调用记录ID |
| `scene` | `varchar(64)` | 否 | `-` | IDX | 业务场景 |
| `task_type` | `varchar(64)` | 否 | `-` | IDX | AI任务类型 |
| `model_config_id` | `bigint unsigned` | 是 | `-` | FK→model_config.id | 模型配置 |
| `prompt_template_id` | `bigint unsigned` | 是 | `-` | FK→prompt_template.id | 提示词模板 |
| `started_at` | `datetime(3)` | 否 | `-` | - | 开始时间 |
| `finished_at` | `datetime(3)` | 是 | `-` | - | 结束时间 |
| `latency_ms` | `int` | 否 | `0` | - | 端到端耗时（毫秒） |
| `status` | `enum('success','failed','degraded')` | 否 | `-` | - | 调用状态 |
| `degraded` | `tinyint(1)` | 否 | `0` | IDX | 是否降级 |
| `prompt_tokens` | `int` | 否 | `0` | - | 输入Token |
| `completion_tokens` | `int` | 否 | `0` | - | 输出Token |
| `total_tokens` | `int` | 否 | `0` | - | 总Token |
| `biz_type` | `varchar(64)` | 是 | `-` | IDX | 业务类型 |
| `biz_id` | `bigint unsigned` | 是 | `-` | - | 业务单据ID |
| `input_digest` | `varchar(512)` | 是 | `-` | - | 脱敏输入摘要 |
| `output_digest` | `varchar(512)` | 是 | `-` | - | 脱敏输出摘要 |
| `error_message` | `varchar(512)` | 是 | `-` | - | 错误信息 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 创建时间 |

#### 5.5.4 `quality_review` — 模型回答质量抽样评分

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 评分ID |
| `call_log_id` | `bigint unsigned` | 否 | `-` | UK; FK→model_call_log.id | 调用记录ID |
| `score` | `tinyint unsigned` | 否 | `-` | - | 人工评分1-5 |
| `review_comment` | `varchar(512)` | 是 | `-` | - | 评语 |
| `reviewer_id` | `bigint unsigned` | 是 | `-` | FK→sys_user.id | 评分人 |
| `reviewed_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 评分时间 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 创建时间 |

#### 5.5.5 `bad_case` — 模型低质量回答坏例库

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 坏例ID |
| `call_log_id` | `bigint unsigned` | 否 | `-` | FK→model_call_log.id | 调用记录ID |
| `scene` | `varchar(64)` | 否 | `-` | - | 业务场景 |
| `issue` | `varchar(512)` | 否 | `-` | - | 问题描述 |
| `status` | `enum('open','resolved')` | 否 | `open` | IDX | 处理状态 |
| `created_by` | `bigint unsigned` | 是 | `-` | FK→sys_user.id | 标记人 |
| `handled_by` | `bigint unsigned` | 是 | `-` | FK→sys_user.id | 处理人 |
| `handled_at` | `datetime(3)` | 是 | `-` | - | 处理时间 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 创建时间 |

### 5.6 互动

#### 5.6.1 `favorite` — 收藏记录，多态目标不建外键

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 收藏ID |
| `user_id` | `bigint unsigned` | 否 | `-` | FK→sys_user.id | 用户ID |
| `target_type` | `enum('knowledge','health_consultation','medical_record')` | 否 | `-` | IDX | 收藏对象类型 |
| `target_id` | `bigint unsigned` | 否 | `-` | - | 收藏对象ID，多态引用由应用层保证 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 收藏时间 |

#### 5.6.2 `notification` — 站内通知

| 字段 | 类型 | 可空 | 默认 | 键 / 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | `bigint unsigned` | 否 | `-` | PK; AUTO | 通知ID |
| `user_id` | `bigint unsigned` | 否 | `-` | FK→sys_user.id | 接收人 |
| `type` | `enum('doctor_reply','audit_result','system')` | 否 | `-` | - | 通知类型 |
| `title` | `varchar(128)` | 否 | `-` | - | 标题 |
| `content` | `varchar(512)` | 否 | `-` | - | 内容 |
| `related_type` | `varchar(64)` | 是 | `-` | IDX | 关联对象类型 |
| `related_id` | `bigint unsigned` | 是 | `-` | - | 关联对象ID |
| `is_read` | `tinyint(1)` | 否 | `0` | - | 是否已读 |
| `read_at` | `datetime(3)` | 是 | `-` | - | 已读时间 |
| `created_at` | `datetime(3)` | 否 | `CURRENT_TIMESTAMP(3)` | - | 创建时间 |


---

## 6. 关键业务规则与数据流

### 6.1 问诊单状态机

`consultation.status` 取值：

| 状态 | 进入条件 | 可执行操作 | 关键时间字段 |
| --- | --- | --- | --- |
| `draft` | 患者创建会话 | 发送首条消息、删除 | `created_at` |
| `in_progress` | 发送首条消息 | 继续对话、提交复核 | `updated_at` |
| `pending` | 患者提交复核 | 医生接诊、患者撤回 | `submitted_at` |
| `processing` | 医生接诊 | 回复、生成并保存病历 | `accepted_at` |
| `completed` | 保存病历并回复患者 | 患者查看、收藏 | `completed_at` |
| `closed` | 患者撤回或待处理超时 | 仅查看 | `closed_at` |

约束与索引：

- `uk_consultation_no` 保证问诊单号唯一。
- `idx_consultation_patient_status` 支撑患者历史记录。
- `idx_consultation_dept_status` 支撑医生工作台按科室取待处理。
- `idx_consultation_doctor_status` 支撑本人处理记录。
- `idx_consultation_risk` 支撑高风险筛选。
- `version` 用于乐观锁，避免并发接诊/保存冲突。

### 6.2 一单一病历

- `medical_record.consultation_id` 唯一，数据库层保证一张问诊单最多一份病历。
- 病历先以 `draft` 存在，医生点击“保存病历并回复患者”后转为 `published`，同时问诊单转为 `completed`。
- 修改已发布病历写入 `medical_record_history`，保存修改前后 JSON 快照、修改人与时间。
- 患者只能读取最新已发布版本；数据库不保存患者可写路径。

### 6.3 知识库状态流转

`knowledge_item.status`：

```
pending → published
pending → rejected → pending（编辑后重提）
published → offline → published（重新审核）
任意状态 → deleted（软删除）
```

- 只有 `published` 内容可被 `health_consultation` 引用与全文检索。
- `knowledge_chunk` 只对已发布内容生成；删除知识时级联删除切分块。
- 驳回原因写入 `review_reason`，上传人与审核人保留外键。
- 软删除保留 `deleted_at`，收藏与历史引用不物理断裂。

### 6.4 模型调用与监控口径

`model_call_log` 是模型监控与数据看板的唯一数据源：

- 每次真实调用记录 `scene`、`task_type`、模型、耗时、状态、Token、是否降级、业务单据。
- `degraded=1` 的记录单独统计，不计入真实成功率。
- `quality_review` 与 `model_call_log` 一对一，评分 1–5，带 CHECK 约束。
- `bad_case` 可多条关联同一次调用，记录问题与处理状态。
- `input_digest` / `output_digest` 只存脱敏摘要，不保存完整敏感对话。

### 6.5 权限与数据范围

- `sys_user.role_type` 用于三端快速路由：`patient` / `doctor` / `admin`。
- `sys_user_role` + `sys_role_permission` 提供管理员细分角色能力。
- 患者数据范围：本人问诊、健康记录、报告、收藏、通知。
- 医生数据范围：本人接诊问诊、本人病历、本科室待处理队列；知识只读检索。
- 管理员：账号资料与统计信息；不可查看完整问诊对话；质量分析只看脱敏摘要。
- 所有关键操作写入 `sys_audit_log`，包括审核、创建账号、禁用、完成问诊、标记坏例。

### 6.6 检查报告的唯一存储

- `file_asset` 保存上传文件元数据；`report` 保存患者、文件、报告类型与解读结果。
- 健康咨询的“报告解读”只写入 `report.interpretation`，不另建报告表。
- `health_consultation.report_id` 软关联报告；报告删除采用 `status='deleted'` + `deleted_at`。

### 6.7 收藏与通知

- `favorite` 使用 `target_type` + `target_id` 多态引用知识、健康咨询、病历。
- 多态目标不建外键，应用层在写入前校验对象存在；对象下架/删除时前端展示“内容已下架”。
- `notification` 按用户、已读状态、时间建复合索引，支撑未读数与消息列表。

### 6.8 演示数据幂等

- `script.sql` 使用 `DROP TABLE IF EXISTS` + `CREATE TABLE`，可重复重建。
- `init_data.sql` 先 `TRUNCATE` 全部业务表，再在事务中按依赖顺序插入；可重复执行。
- `demo_seed_state` 记录种子批次、版本、完成时间与数量摘要，便于排查“是否已初始化”。

---

## 7. 索引与性能设计

### 7.1 关键索引

| 场景 | 索引 | 说明 |
| --- | --- | --- |
| 患者问诊列表 | `idx_consultation_patient_status` | 患者+状态+时间 |
| 医生待处理队列 | `idx_consultation_dept_status` | 科室+状态+提交时间 |
| 医生本人处理记录 | `idx_consultation_doctor_status` | 医生+状态 |
| 高风险优先 | `idx_consultation_risk` | 风险等级+状态 |
| 问诊消息 | `uk_consultation_message_seq` | 问诊内顺序唯一 |
| 健康指标趋势 | `idx_health_record_patient_metric_time` | 患者+指标+时间 |
| 知识检索 | `ft_knowledge_search` | 标题/摘要/正文 ngram 全文索引 |
| 知识切分检索 | `ft_knowledge_chunk_content` | 切分内容 ngram 全文索引 |
| 知识状态列表 | `idx_knowledge_status_category` | 状态+分类 |
| 病历检索 | `ft_medical_record_search` | 主诉/现病史/诊断/医嘱 ngram 全文索引 |
| 模型调用统计 | `idx_model_call_scene_time` / `idx_model_call_task_time` | 场景/任务+时间 |
| 降级统计 | `idx_model_call_degraded_time` | 降级+时间 |
| 通知未读 | `idx_notification_user_read_time` | 用户+已读+时间 |
| 审计查询 | `idx_audit_actor_time` / `idx_audit_action_time` | 操作人/动作+时间 |

### 7.2 设计说明

- 复合索引遵循“等值列在前、范围/排序列在后”的原则。
- 外键列均有索引覆盖，避免 InnoDB 隐式加索引与锁范围扩大。
- 全文索引使用 `WITH PARSER ngram`，适配中文；生产规模扩大后可替换为独立搜索引擎或向量库，接口保持不变。
- 演示数据量小，看板可实时聚合；真实规模下建议增加按日汇总表或缓存，不在本阶段引入。
- 审计日志与模型调用日志增长较快，后续可按月分区或归档；当前保持单表。

---

## 8. 初始化数据说明

### 8.1 账号

所有演示账号密码统一为 `demo1234`，`password_hash` 使用 BCrypt（`$2b$10$...`）。生产环境必须替换为真实密码策略与密钥管理。

| 账号 | 角色 | 说明 |
| --- | --- | --- |
| `admin@demo` | 超级管理员 | 陈默 |
| `content@demo` | 内容管理员 | 苏蔓 |
| `doctor@demo` | 医生 | 周砚，呼吸内科 |
| `luqh@demo` | 医生 | 陆清和，心内科 |
| `jiangz@demo` | 医生 | 江照，皮肤科 |
| `wenyan@demo` | 医生 | 温言，儿科 |
| `patient@demo` | 患者 | 林知夏 |
| `guyz@demo` | 患者 | 顾一舟 |
| `shenwan@demo` | 患者 | 沈晚 |
| `zhouya@demo` | 患者 | 周予安 |
| `xutang@demo` | 患者 | 许棠 |
| `songyu@demo` | 患者 | 宋屿 |
| `luyao@demo` | 患者（禁用） | 陆遥，无业务活动，用于演示禁用态 |

### 8.2 数据规模

| 数据 | 数量 | 覆盖 |
| --- | --- | --- |
| 科室 | 6 | 呼吸、心内、皮肤、儿科、耳鼻喉、全科 |
| 账号 | 13 | 1 超级管理员、1 内容管理员、4 医生、7 患者（含 1 禁用） |
| 角色 / 权限 | 4 / 10 | 患者、医生、超级管理员、内容管理员 |
| 知识分类 | 7 | 呼吸、心内、皮肤、儿科、耳鼻喉、药学、检验 |
| 知识内容 | 30 | 20 已发布、4 待审核、2 已驳回、2 已下架、2 软删除 |
| 相似病例 | 15 | 5 个科室 |
| 问诊单 | 20 | 1 草稿、2 进行中、5 待处理、1 处理中、10 已完成、1 已关闭 |
| 病历 | 10 | 与已完成问诊一一对应 |
| 健康记录 | 18 | 6 名患者各 3 条，含异常值 |
| 健康咨询 | 10 | 疾病、用药、报告三类 |
| 检查报告 | 4 | 血常规、胸片、心电图、动态心电图 |
| 模型调用 | 100 | 91 成功、4 失败、5 降级 |
| 质量评分 | 5 | 1–5 分抽样 |
| 坏例 | 2 | 1 待处理、1 已处理 |
| 相似病例快照 | 9 | 3 张问诊单各 3 条 |
| 收藏 / 通知 | 4 / 6 | 患者与医生 |
| 审计日志 | 6 | 审核、创建账号、完成问诊、坏例等 |

### 8.3 查询校验

初始化脚本末尾会输出核心表数量。也可手动执行：

```sql
SELECT status, COUNT(*) FROM consultation GROUP BY status;
SELECT status, COUNT(*) FROM knowledge_item GROUP BY status;
SELECT status, COUNT(*) FROM model_call_log GROUP BY status;
SELECT COUNT(*) FROM medical_record;
```

预期与 8.2 节一致。

---

## 9. 运行与验证

### 9.1 前置条件

- MySQL 8.0.41 或更高版本。
- 已启用 `ngram` 全文解析器（MySQL 8.0 默认内置）。
- 使用支持 `utf8mb4` 的客户端。

### 9.2 执行顺序

```bash
mysql -u root -p < docs/design/db/script.sql
mysql -u root -p < docs/design/db/init_data.sql
```

`script.sql` 会创建 `chengming_med` 数据库并重建全部表；`init_data.sql` 会清空业务表后写入演示数据，两个脚本均可重复执行。

### 9.3 验证记录

本设计已在隔离的 MySQL 8.0.41 实例中实际执行验证：

- `script.sql` 执行成功，35 张表创建完成。
- `init_data.sql` 首次执行与重复执行均成功，核心数量为：科室 6、账号 13、知识 30、病例 15、问诊 20、病历 10、模型调用 100。
- 中文全文检索 `MATCH(...) AGAINST('咳嗽')` 可命中 4 条知识。
- 禁用账号无待处理/处理中问诊，避免与 PRD 第 3.7 节冲突。

---

## 10. 假设、限制与后续

### 10.1 假设

1. 演示环境为单库单实例，不引入分库分表、读写分离。
2. 时间按本地时区解释，应用与数据库时区保持一致。
3. 文件实际存储在本地或对象存储，`file_asset.storage_key` 只保存不透明键。
4. 相似病例的相似度由应用层计算后写入 `consultation_similar_case`，数据库不做向量计算。
5. 管理员角色至少包含超级管理员与内容管理员，其他细分角色可继续通过 RBAC 表扩展。

### 10.2 已知限制

- `favorite` 为多态引用，目标删除/下架由应用层处理，数据库不建外键。
- `sys_user.display_name` 与 `patient_profile.nickname` / `doctor_profile.real_name` 存在展示冗余；列表查询优先使用快照，详情页以资料表为准。
- 问诊状态机由应用层保证，数据库只通过枚举与时间字段约束，不使用触发器。
- 模型调用日志与审计日志未分区，真实规模下需要归档或分区。
- 全文检索为演示级中文检索，不等同于生产 RAG 检索质量。

### 10.3 后续演进

1. 引入 Flyway/Liquibase 管理迁移，替代手工执行 `script.sql`。
2. 增加按日统计汇总表或缓存，降低看板实时聚合压力。
3. 引入向量表或外部向量库，支持语义检索；`knowledge_chunk` 可保留为切分源。
4. 对 `sys_audit_log`、`model_call_log` 按月分区或归档。
5. 为病历、知识内容增加版本表或内容快照，满足更严格的审计要求。

---

## 11. 变更记录

| 版本 | 日期 | 变更内容 | 作者 |
| --- | --- | --- | --- |
| v0.1 | 2026-12-04 | 初版数据库设计，覆盖 35 张表、初始化数据与验证记录 | 项目组 |
