# 澄明医疗 AI 智能医疗平台 API 文档

| 项目 | 内容 |
| --- | --- |
| 文档版本 | v1.0 |
| 生成日期 | 2026-12-09 |
| 对应代码 | `626d92d`（标准分层重构后） |
| 服务名 | `chengming-med-backend` |
| Base URL | `http://127.0.0.1:8080` |
| API 前缀 | `/api` |
| 认证方式 | Bearer Token（登录后签发） |
| 数据格式 | `application/json; charset=UTF-8` |
| 文档状态 | 待用户复核 |

> 本文档依据 `docs/prd/PROJECT_PRD.md`、`docs/test/backend/BACKEND_TEST_REPORT.md` 与 `backend/` 当前代码生成，按 OpenAPI/Swagger 风格组织，共覆盖 **20 个 Controller、87 个 HTTP 接口**。
>
> 当前项目未引入 springdoc，因此没有可交互的 `/swagger-ui`；本文档为静态 Markdown 版本。UI 原型 `docs/design/ui/` 使用模拟数据，不调用这些接口。

---

## 1. 快速开始

### 1.1 启动后端

```bash
cd backend
cp .env.example .env      # 填写 DB_USERNAME / DB_PASSWORD
./mvnw spring-boot:run
```

默认端口 `8080`。数据库初始化为：

```bash
mysql -u root -p < docs/design/db/script.sql
mysql -u root -p < docs/design/db/init_data.sql
```

### 1.2 登录获取 Token

```bash
curl -X POST http://127.0.0.1:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin@demo","password":"demo1234"}'
```

响应中的 `data.token` 即会话令牌。后续请求统一携带：

```http
Authorization: Bearer <token>
```

### 1.3 健康检查

```bash
curl http://127.0.0.1:8080/api/health
```

`data.database` 为 `up` 表示数据库连接正常，`down` 表示连接失败（此时依赖数据库的接口会返回 500）。

### 1.4 演示账号

| 账号 | 角色 | 说明 |
| --- | --- | --- |
| `patient@demo` | 患者 | 林知夏 |
| `doctor@demo` | 医生 | 周砚，呼吸内科 |
| `luqh@demo` | 医生 | 陆清和，心血管内科 |
| `admin@demo` | 超级管理员 | 陈默 |
| `content@demo` | 内容管理员 | 苏蔓 |

统一密码：`demo1234`。

---

## 2. 通用约定

### 2.1 统一响应结构

```json
{
  "code": 0,
  "message": "ok",
  "data": {}
}
```

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `code` | integer | `0` 表示成功；失败时与 HTTP 状态码一致（400/401/403/404/409/500） |
| `message` | string | 成功为 `ok`，失败为可读中文提示 |
| `data` | any | 业务数据；空操作或错误响应可能省略该字段 |

> 项目配置了 `default-property-inclusion: non_null`，值为 `null` 的字段默认不会出现在 JSON 中。

成功空操作示例：

```json
{"code":0,"message":"ok"}
```

业务错误示例：

```json
{"code":400,"message":"请求参数格式不正确"}
```

认证拦截器错误示例：

```json
{"code":401,"message":"请先登录","data":null}
```

### 2.2 HTTP 状态码与错误

| HTTP | code | 含义 | 典型场景 |
| ---: | ---: | --- | --- |
| 200 | 0 | 成功 | 查询、创建、更新、删除成功 |
| 400 | 400 | 参数错误 | 字段长度、格式、枚举、范围不合法 |
| 401 | 401 | 未认证 | 缺少 Token、Token 失效、会话过期、账号被禁用 |
| 403 | 403 | 无权限 | 角色不匹配、跨科室访问、访问他人数据 |
| 404 | 404 | 资源不存在 | 问诊、病历、知识、报告、用户等不存在 |
| 405 | 405 | 方法不支持 | 使用了错误的 HTTP Method |
| 409 | 409 | 状态冲突 | 重复收藏、状态机不允许、并发接诊失败、账号重复 |
| 500 | 500 | 服务端错误 | 数据库不可用、未预期异常 |

### 2.3 认证与会话

- 登录成功后签发随机 Token，数据库只保存 Token 的 SHA-256 哈希。
- 默认会话有效期 **7 天**，可通过 `AUTH_SESSION_DAYS` 调整；登录响应的 `expiresAt` 为过期时间。
- `POST /api/auth/logout` 只撤销当前 Token。
- `POST /api/auth/change-password` 修改成功后会撤销该账号的全部会话，客户端必须重新登录。
- 被禁用账号的全部会话立即失效；已登录用户下一次请求返回 401。
- 公开接口仅包括：`POST /api/auth/login`、`POST /api/auth/register`、`GET /api/health`、`GET /api/demo/status`。

### 2.4 权限矩阵

| 权限编码 | 说明 | 患者 | 医生 | 超级管理员 | 内容管理员 |
| --- | --- | :---: | :---: | :---: | :---: |
| `consultation.use` | 使用智能问诊/健康咨询 | ✅ |  |  |  |
| `consultation.process` | 接诊、辅助诊断、病历 |  | ✅ |  |  |
| `knowledge.read_published` | 检索已发布知识 | ✅ | ✅ |  |  |
| `profile.self.manage` | 维护本人资料 | ✅ | ✅ | ✅ | ✅ |
| `admin.dashboard.view` | 查看数据看板 |  |  | ✅ | ✅ |
| `admin.user.manage` | 管理用户 |  |  | ✅ |  |
| `admin.knowledge.manage` | 管理知识库 |  |  | ✅ | ✅ |
| `admin.monitor.view` | 查看模型监控 |  |  | ✅ |  |
| `admin.settings.manage` | 管理系统设置 |  |  | ✅ |  |
| `admin.audit.view` | 查看审计日志 |  |  | ✅ | ✅ |

> `profile.self.manage` 只是进入接口的第一道权限；患者资料、健康档案、个人中心等接口内部还会校验 `roleType=patient`，医生设置接口内部还会校验 `roleType=doctor`。

### 2.5 分页

分页接口统一返回：

```json
{
  "items": [],
  "total": 0,
  "page": 1,
  "pageSize": 20
}
```

- `page` 从 1 开始；小于 1 会按 1 处理。
- 不同接口的 `pageSize` 上限不同，详见各接口说明；超过上限会被截断。
- 列表默认按业务时间倒序，特殊排序在各接口中说明。

### 2.6 时间与 ID

- 时间使用 ISO-8601 本地时间，时区 `Asia/Shanghai`，例如 `2026-12-04T16:00:00.123`。
- 日期字段使用 `yyyy-MM-dd`，例如 `2026-12-04`。
- 业务主键为 `BIGINT`；问诊单另有业务单号 `consultationNo`（如 `C-20261204-ABC123`）。
- 金额/度量使用 JSON number；Token 用量为整数。

### 2.7 枚举

| 枚举 | 取值 | 说明 |
| --- | --- | --- |
| 用户角色 `roleType` | `patient` / `doctor` / `admin` | 患者/医生/管理员 |
| RBAC 角色 `role.code` | `patient` / `doctor` / `admin_super` / `admin_content` | 患者/医生/超级管理员/内容管理员 |
| 用户状态 `status` | `active` / `disabled` / `deleted` | 正常/禁用/已注销 |
| 问诊状态 | `draft` / `in_progress` / `pending` / `processing` / `completed` / `closed` | 草稿/进行中/待处理/处理中/已完成/已关闭 |
| 风险等级 | `low` / `medium` / `high` | 低/中/高；`high` 会展示红旗提示 |
| 严重程度 | `mild` / `moderate` / `severe` | 轻/中/重 |
| 消息发送方 | `patient` / `ai` / `doctor` / `system` | 患者/AI/医生/系统 |
| 消息类型 | `text` / `summary` / `system` | 文本/摘要/系统 |
| 知识状态 | `pending` / `published` / `rejected` / `offline` / `deleted` | 待审核/已发布/已驳回/已下架/已删除 |
| 健康咨询类型 | `disease` / `medication` / `report` | 疾病问答/用药指导/报告解读 |
| 健康咨询来源 | `knowledge` / `ai` / `fallback` | 知识库/AI/降级兜底 |
| 健康指标类型 | `blood_pressure` / `blood_glucose` / `weight` / `temperature` / `heart_rate` / `other` | 血压/血糖/体重/体温/心率/其他 |
| 报告状态 | `uploaded` / `interpreted` / `deleted` | 已上传/已解读/已删除 |
| 收藏对象 | `knowledge` / `health_consultation` / `medical_record` | 知识/健康咨询/病历 |
| 通知类型 | `doctor_reply` / `audit_result` / `system` | 医生回复/审核结果/系统 |
| 病历状态 | `draft` / `published` | 草稿/已发布 |
| 病历操作 | `save` / `publish` | 保存草稿/保存并发布 |
| 工作状态 | `online` / `offline` | 在线/离线 |
| 模型调用状态 | `success` / `failed` / `degraded` | 成功/失败/降级 |
| 坏例状态 | `open` / `resolved` | 待处理/已解决 |
| 审计结果 | `success` / `failure` | 成功/失败 |
| 配置值类型 | `string` / `int` / `decimal` / `boolean` / `json` | 字符串/整数/小数/布尔/JSON |

### 2.8 AI 与医疗安全

- 所有 AI 相关响应均包含 `disclaimer` 字段；前端必须展示。
- AI 不可用时返回降级内容，并在响应中标记 `degraded=true`，流程不中断。
- 红旗症状由独立规则识别，不依赖模型；命中后立即提示拨打 120 或前往急诊。
- 接口不返回确诊结论与个体化处方剂量。
- 管理员接口不返回完整问诊对话；模型监控只返回脱敏摘要 `inputDigest` / `outputDigest`。

### 2.9 请求头与跨域

| 请求头 | 必填 | 说明 |
| --- | --- | --- |
| `Authorization` | 除公开接口外必填 | `Bearer <token>` |
| `Content-Type` | 有请求体时必填 | `application/json` |
| `Accept` | 否 | 建议 `application/json` |

当前未使用 Cookie 认证，Token 必须放在 `Authorization` 头中。默认允许以下前端来源跨域：

```text
http://127.0.0.1:4173
http://localhost:4173
http://127.0.0.1:5173
http://localhost:5173
```

可通过 `CORS_ALLOWED_ORIGINS` 覆盖，多个来源用逗号分隔。

---

## 3. 接口总览

| # | 分组 | 方法 | 路径 | 权限 | 说明 |
| ---: | --- | --- | --- | --- | --- |
| 1 | 系统 | GET | `/api/health` | 公开 | 健康检查 |
| 2 | 系统 | GET | `/api/demo/status` | 公开 | 演示数据状态 |
| 3 | 认证 | POST | `/api/auth/login` | 公开 | 登录 |
| 4 | 认证 | POST | `/api/auth/register` | 公开 | 患者注册 |
| 5 | 认证 | POST | `/api/auth/logout` | 登录 | 退出登录 |
| 6 | 认证 | GET | `/api/auth/me` | 登录 | 当前用户 |
| 7 | 认证 | POST | `/api/auth/change-password` | 登录 | 修改密码 |
| 8 | 患者 | GET | `/api/patient/profile` | `profile.self.manage` | 查看患者资料 |
| 9 | 患者 | PUT | `/api/patient/profile` | `profile.self.manage` | 更新患者资料 |
| 10 | 问诊 | POST | `/api/patient/consultations` | `consultation.use` | 创建问诊 |
| 11 | 问诊 | POST | `/api/patient/consultations/{id}/messages` | `consultation.use` | 发送消息 |
| 12 | 问诊 | POST | `/api/patient/consultations/{id}/analyze` | `consultation.use` | 生成症状分析 |
| 13 | 问诊 | POST | `/api/patient/consultations/{id}/submit` | `consultation.use` | 提交医生复核 |
| 14 | 问诊 | POST | `/api/patient/consultations/{id}/withdraw` | `consultation.use` | 撤回问诊 |
| 15 | 问诊 | GET | `/api/patient/consultations` | `consultation.use` | 我的问诊列表 |
| 16 | 问诊 | GET | `/api/patient/consultations/{id}` | `consultation.use` | 问诊详情 |
| 17 | 健康咨询 | POST | `/api/patient/health-consultations` | `consultation.use` | 发起健康咨询 |
| 18 | 健康咨询 | GET | `/api/patient/health-consultations` | `consultation.use` | 咨询记录 |
| 19 | 健康咨询 | GET | `/api/patient/health-consultations/{id}` | `consultation.use` | 咨询详情 |
| 20 | 健康档案 | GET | `/api/patient/health-records` | `profile.self.manage` | 健康指标列表 |
| 21 | 健康档案 | POST | `/api/patient/health-records` | `profile.self.manage` | 新增健康指标 |
| 22 | 健康档案 | DELETE | `/api/patient/health-records/{id}` | `profile.self.manage` | 删除健康指标 |
| 23 | 健康档案 | GET | `/api/patient/health-records/trends` | `profile.self.manage` | 指标趋势 |
| 24 | 健康档案 | GET | `/api/patient/reports` | `profile.self.manage` | 检查报告列表 |
| 25 | 健康档案 | GET | `/api/patient/reports/{id}` | `profile.self.manage` | 检查报告详情 |
| 26 | 健康档案 | GET | `/api/patient/medical-records` | `profile.self.manage` | 已发布病历列表 |
| 27 | 健康档案 | GET | `/api/patient/medical-records/{id}` | `profile.self.manage` | 已发布病历详情 |
| 28 | 个人中心 | GET | `/api/patient/center/favorites` | `profile.self.manage` | 收藏列表 |
| 29 | 个人中心 | POST | `/api/patient/center/favorites` | `profile.self.manage` | 新增收藏 |
| 30 | 个人中心 | DELETE | `/api/patient/center/favorites/{id}` | `profile.self.manage` | 取消收藏 |
| 31 | 个人中心 | GET | `/api/patient/center/notifications` | `profile.self.manage` | 通知列表 |
| 32 | 个人中心 | POST | `/api/patient/center/notifications/{id}/read` | `profile.self.manage` | 标记已读 |
| 33 | 个人中心 | POST | `/api/patient/center/notifications/read-all` | `profile.self.manage` | 全部已读 |
| 34 | 个人中心 | GET | `/api/patient/center/summary` | `profile.self.manage` | 个人汇总 |
| 35 | 个人中心 | POST | `/api/patient/center/account/cancel` | `profile.self.manage` | 注销账号 |
| 36 | 知识 | GET | `/api/knowledge/search` | `knowledge.read_published` | 知识检索 |
| 37 | 知识 | GET | `/api/knowledge/categories` | `knowledge.read_published` | 已启用分类 |
| 38 | 知识 | GET | `/api/knowledge/{id}` | `knowledge.read_published` | 已发布知识详情 |
| 39 | 工作台 | GET | `/api/doctor/workbench/stats` | `consultation.process` | 工作台统计 |
| 40 | 工作台 | GET | `/api/doctor/workbench/pending` | `consultation.process` | 待处理列表 |
| 41 | 工作台 | GET | `/api/doctor/workbench/processing` | `consultation.process` | 处理中列表 |
| 42 | 工作台 | GET | `/api/doctor/consultations/{id}` | `consultation.process` | 医生查看问诊 |
| 43 | 工作台 | POST | `/api/doctor/consultations/{id}/accept` | `consultation.process` | 接诊 |
| 44 | 辅助诊断 | GET | `/api/doctor/consultations/{id}/diagnosis` | `consultation.process` | 辅助诊断 |
| 45 | 病历 | GET | `/api/doctor/consultations/{consultationId}/record` | `consultation.process` | 查询病历 |
| 46 | 病历 | POST | `/api/doctor/consultations/{consultationId}/record/draft` | `consultation.process` | 生成病历草稿 |
| 47 | 病历 | PUT | `/api/doctor/consultations/{consultationId}/record` | `consultation.process` | 保存/发布病历 |
| 48 | 病历 | GET | `/api/doctor/consultations/{consultationId}/record/history` | `consultation.process` | 病历修改历史 |
| 49 | 医生设置 | GET | `/api/doctor/settings/profile` | `profile.self.manage` | 医生资料 |
| 50 | 医生设置 | PUT | `/api/doctor/settings/profile` | `profile.self.manage` | 更新医生资料 |
| 51 | 医生设置 | PUT | `/api/doctor/settings/work-status` | `profile.self.manage` | 切换工作状态 |
| 52 | 医生设置 | GET | `/api/doctor/settings/departments` | `profile.self.manage` | 科室列表 |
| 53 | 看板 | GET | `/api/admin/dashboard/overview` | `admin.dashboard.view` | 数据看板 |
| 54 | 用户管理 | GET | `/api/admin/users` | `admin.user.manage` | 用户列表 |
| 55 | 用户管理 | GET | `/api/admin/users/{id}` | `admin.user.manage` | 用户详情 |
| 56 | 用户管理 | POST | `/api/admin/users/staff` | `admin.user.manage` | 创建医生/管理员 |
| 57 | 用户管理 | PUT | `/api/admin/users/{id}/status` | `admin.user.manage` | 启用/禁用 |
| 58 | 用户管理 | POST | `/api/admin/users/{id}/reset-password` | `admin.user.manage` | 重置密码 |
| 59 | 用户管理 | PUT | `/api/admin/users/{id}/department` | `admin.user.manage` | 调整医生科室 |
| 60 | 知识管理 | GET | `/api/admin/knowledge` | `admin.knowledge.manage` | 知识列表 |
| 61 | 知识管理 | GET | `/api/admin/knowledge/categories` | `admin.knowledge.manage` | 全部分类 |
| 62 | 知识管理 | POST | `/api/admin/knowledge/categories` | `admin.knowledge.manage` | 新增分类 |
| 63 | 知识管理 | PUT | `/api/admin/knowledge/categories/{id}` | `admin.knowledge.manage` | 更新分类 |
| 64 | 知识管理 | DELETE | `/api/admin/knowledge/categories/{id}` | `admin.knowledge.manage` | 删除分类 |
| 65 | 知识管理 | GET | `/api/admin/knowledge/{id}` | `admin.knowledge.manage` | 知识详情（任意状态） |
| 66 | 知识管理 | POST | `/api/admin/knowledge` | `admin.knowledge.manage` | 创建知识 |
| 67 | 知识管理 | PUT | `/api/admin/knowledge/{id}` | `admin.knowledge.manage` | 更新知识 |
| 68 | 知识管理 | POST | `/api/admin/knowledge/{id}/review` | `admin.knowledge.manage` | 审核/上下架 |
| 69 | 知识管理 | DELETE | `/api/admin/knowledge/{id}` | `admin.knowledge.manage` | 软删除知识 |
| 70 | 模型监控 | GET | `/api/admin/monitor/overview` | `admin.monitor.view` | 监控概览 |
| 71 | 模型监控 | GET | `/api/admin/monitor/calls` | `admin.monitor.view` | 调用记录 |
| 72 | 模型监控 | GET | `/api/admin/monitor/calls/{id}` | `admin.monitor.view` | 调用详情 |
| 73 | 模型监控 | GET | `/api/admin/monitor/sample` | `admin.monitor.view` | 质量抽样 |
| 74 | 模型监控 | POST | `/api/admin/monitor/calls/{id}/review` | `admin.monitor.view` | 质量评分 |
| 75 | 模型监控 | GET | `/api/admin/monitor/quality` | `admin.monitor.view` | 评分列表 |
| 76 | 模型监控 | GET | `/api/admin/monitor/bad-cases` | `admin.monitor.view` | 坏例列表 |
| 77 | 模型监控 | POST | `/api/admin/monitor/bad-cases` | `admin.monitor.view` | 标记坏例 |
| 78 | 模型监控 | POST | `/api/admin/monitor/bad-cases/{id}/resolve` | `admin.monitor.view` | 解决坏例 |
| 79 | 系统设置 | GET | `/api/admin/settings/configs` | `admin.settings.manage` | 配置列表 |
| 80 | 系统设置 | PUT | `/api/admin/settings/configs/{key}` | `admin.settings.manage` | 更新配置 |
| 81 | 系统设置 | GET | `/api/admin/settings/roles` | `admin.settings.manage` | 角色权限 |
| 82 | 系统设置 | GET | `/api/admin/settings/permissions` | `admin.settings.manage` | 权限点 |
| 83 | 系统设置 | PUT | `/api/admin/settings/roles/{code}/permissions` | `admin.settings.manage` | 更新角色权限 |
| 84 | 系统设置 | GET | `/api/admin/settings/models` | `admin.settings.manage` | 模型配置 |
| 85 | 系统设置 | PUT | `/api/admin/settings/models/{id}` | `admin.settings.manage` | 更新模型参数 |
| 86 | 系统设置 | PUT | `/api/admin/settings/demo-mode` | `admin.settings.manage` | 演示模式开关 |
| 87 | 审计 | GET | `/api/admin/audit-logs` | `admin.audit.view` | 审计日志 |

---

## 4. 系统与认证

### 4.1 `GET /api/health`

健康检查。公开接口。

**权限**：公开

**响应 200**

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "service": "chengming-med",
    "time": "2026-12-09T18:00:00.123",
    "database": "up",
    "status": "ok"
  }
}
```

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `service` | string | 服务名 |
| `time` | string | 服务端当前时间 |
| `database` | string | `up` / `down` |
| `status` | string | `ok` / `degraded` |

> 即使数据库不可用，该接口仍返回 HTTP 200，但 `database=down`、`status=degraded`。

---

### 4.2 `GET /api/demo/status`

查看演示数据种子批次与当前数据量。公开接口。

**权限**：公开

**响应 200**

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "seedKey": "standard_demo_v1",
    "seedVersion": 1,
    "status": "completed",
    "seededAt": "2026-12-04T15:41:55.904",
    "detail": "{\"departments\":6,\"users\":13,\"knowledge_items\":30}",
    "counts": {
      "departments": 6,
      "users": 13,
      "knowledge": 30,
      "cases": 15,
      "consultations": 20,
      "medicalRecords": 10,
      "healthRecords": 18,
      "modelCalls": 100
    },
    "demoMode": false
  }
}
```

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `seedKey` | string | 种子批次标识；未初始化时为 `未初始化` |
| `seedVersion` | integer | 种子版本 |
| `status` | string | `completed` / `pending` / `running` / `failed` / `missing` |
| `seededAt` | string | 完成时间，可能省略 |
| `detail` | string | 种子明细 JSON 字符串 |
| `counts` | object | 当前业务表数量 |
| `demoMode` | boolean | 是否开启演示模式 |

---

### 4.3 `POST /api/auth/login`

账号密码登录，签发会话令牌。公开接口。

**权限**：公开

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `username` | string | 是 | 登录账号 |
| `password` | string | 是 | 登录密码 |

```json
{"username":"patient@demo","password":"demo1234"}
```

**响应 200**

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "token": "8Jx...（示例令牌）",
    "expiresAt": "2026-12-16T09:00:00",
    "user": {
      "id": 10,
      "username": "patient@demo",
      "displayName": "林知夏",
      "roleType": "patient",
      "phone": "13800001001",
      "email": "patient@demo.local",
      "status": "active",
      "permissions": ["consultation.use", "profile.self.manage", "knowledge.read_published"]
    }
  }
}
```

**常见错误**

| HTTP | 场景 |
| ---: | --- |
| 400 | 账号或密码为空 |
| 401 | 账号不存在、密码错误、账号禁用、账号已注销 |
| 403 | 医生账号未绑定科室 |

---

### 4.4 `POST /api/auth/register`

患者注册。注册成功后需再调用登录接口。公开接口。

**权限**：公开

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `username` | string | 是 | 3-64 位字母、数字或 `_ . @ -`，唯一 |
| `password` | string | 是 | 8-64 位，必须同时包含字母和数字 |
| `displayName` | string | 是 | 2-64 个字符 |
| `phone` | string | 否 | 11 位手机号，唯一 |
| `email` | string | 否 | 邮箱格式 |

```json
{
  "username": "newpatient@demo",
  "password": "demo1234",
  "displayName": "新患者",
  "phone": "13800001999",
  "email": "newpatient@demo.local"
}
```

**响应 200**：`data` 为 `UserView`，包含新建患者账号与默认权限。

**常见错误**：400 参数格式；409 账号或手机号已注册。

---

### 4.5 `POST /api/auth/logout`

退出登录，撤销当前 Token。

**权限**：登录即可

**请求头**：`Authorization: Bearer <token>`

**响应 200**

```json
{"code":0,"message":"ok"}
```

> 不传 Token 时也不会报错，但不会有撤销效果；建议客户端始终携带。

---

### 4.6 `GET /api/auth/me`

获取当前登录用户信息。

**权限**：登录即可

**响应 200**：`data` 为 `UserView`。

**常见错误**：401 未登录、Token 失效、账号状态异常。

---

### 4.7 `POST /api/auth/change-password`

修改当前账号密码。成功后撤销全部会话。

**权限**：登录即可

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `oldPassword` | string | 是 | 原密码 |
| `newPassword` | string | 是 | 8-64 位，含字母和数字，不能与原密码相同 |

```json
{"oldPassword":"demo1234","newPassword":"newpass123"}
```

**响应 200**

```json
{"code":0,"message":"ok"}
```

**常见错误**：400 原密码错误、新密码不合规；401 未登录。

> 修改成功后，当前 Token 也会失效，必须重新登录。

---

## 5. 患者端

### 5.1 患者资料

#### 5.1.1 `GET /api/patient/profile`

查看当前患者资料与健康基础信息。

**权限**：`profile.self.manage` + 患者角色

**响应 200**：`data` 为 `PatientProfileView`。

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "userId": 10,
    "username": "patient@demo",
    "displayName": "林知夏",
    "nickname": "林知夏",
    "gender": "female",
    "birthDate": "1995-05-01",
    "age": 31,
    "heightCm": 165.0,
    "weightKg": 52.0,
    "allergyHistory": "青霉素过敏",
    "pastMedicalHistory": "轻度贫血（2024年确诊）",
    "phone": "13800001001",
    "email": "patient@demo.local"
  }
}
```

**常见错误**：403 非患者账号；404 患者资料不存在。

---

#### 5.1.2 `PUT /api/patient/profile`

更新当前患者资料。

**权限**：`profile.self.manage` + 患者角色

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `nickname` | string | 是 | 2-64 个字符 |
| `gender` | string | 否 | `female` / `male` / `other` / `unknown`，默认 `unknown` |
| `birthDate` | string(date) | 否 | 1900-01-01 至今天 |
| `heightCm` | number | 否 | 50-250 |
| `weightKg` | number | 否 | 2-300 |
| `allergyHistory` | string | 否 | 过敏史 |
| `pastMedicalHistory` | string | 否 | 既往病史 |
| `phone` | string | 否 | 11 位手机号，不能与其他账号重复 |
| `email` | string | 否 | 邮箱格式 |

```json
{
  "nickname": "林知夏",
  "gender": "female",
  "birthDate": "1995-05-01",
  "heightCm": 166,
  "weightKg": 53,
  "allergyHistory": "青霉素过敏",
  "pastMedicalHistory": "轻度贫血（2024年确诊）",
  "phone": "13800001001",
  "email": "patient@demo.local"
}
```

**响应 200**：更新后的 `PatientProfileView`。

**常见错误**：400 字段不合法；409 手机号已被其他账号使用；403 非患者。

> 该接口更新 `patient_profile` 与账号联系方式；账号显示名 `displayName` 不会被昵称覆盖。

---

### 5.2 智能问诊

#### 5.2.1 `POST /api/patient/consultations`

创建问诊草稿，自动带入患者既往史与过敏史，并生成首条 AI 问候消息。

**权限**：`consultation.use` + 患者角色

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `chiefComplaint` | string | 是 | 主诉，2-255 个字符 |

```json
{"chiefComplaint":"咳嗽三天，伴咽痛"}
```

**响应 200**：`data` 为 `ConsultationDetail`，其中 `consultation.status=draft`、`messages` 含首条 AI 消息。

**常见错误**

| HTTP | 场景 |
| ---: | --- |
| 400 | 主诉长度不合法 |
| 409 | 当日问诊次数达到上限（默认 20 次，可由 `consultation.daily_limit` 配置） |

---

#### 5.2.2 `POST /api/patient/consultations/{id}/messages`

发送患者消息，触发 AI 追问或红旗拦截。

**权限**：`consultation.use` + 患者本人

**路径参数**：`id` 问诊 ID

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `content` | string | 是 | 1-1000 个字符 |

```json
{"content":"咳嗽三天了，白天晚上都咳，伴咽痛"}
```

**响应 200**：`data` 为 `SendMessageResponse`：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `detail` | `ConsultationDetail` | 最新问诊详情，`messages` 最后一条为 AI 回复 |
| `degraded` | boolean | AI 是否降级 |

**行为说明**

- 草稿状态下发送第一条患者消息后，状态自动转为 `in_progress`。
- 默认最多 10 轮患者消息（`consultation.max_rounds`）；达到上限后返回 409。
- 每轮消息都会更新症状槽位（持续时间、严重程度、体温、伴随症状、既往史、过敏史、用药）。
- 命中红旗症状时立即写入高风险与“立即就医”提示，不再调用模型。

**常见错误**

| HTTP | 场景 |
| ---: | --- |
| 400 | 消息长度不合法 |
| 403 | 非本人问诊 |
| 404 | 问诊不存在 |
| 409 | 已提交/已完成/已关闭，或达到轮次上限 |

---

#### 5.2.3 `POST /api/patient/consultations/{id}/analyze`

生成结构化症状分析、就诊建议与建议科室。

**权限**：`consultation.use` + 患者本人

**路径参数**：`id` 问诊 ID

**无请求体**

**前置条件**

- 问诊状态为 `draft` / `in_progress`。
- 正常问诊：至少 3 条患者消息，且“持续时间、伴随症状、既往史”三项中至少采集到 2 项。
- 红旗症状：豁免上述轮次与槽位要求。

**响应 200**：`data` 为 `AnalysisView`。

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "summary": "主诉：咳嗽三天；持续时间：3天；伴随症状：咳嗽、咽痛；既往史：无特殊；过敏史：未提供。",
    "analysis": "症状以呼吸系统表现为主，目前信息不足以给出确诊结论，建议结合线下检查进一步判断。",
    "advice": "注意休息与补水，记录症状变化；若出现呼吸困难、持续高热或明显加重，请及时线下就医。",
    "suggestedDepartmentId": 1,
    "suggestedDepartmentName": "呼吸内科",
    "urgency": "2-3 天内门诊",
    "riskLevel": "low",
    "symptomCategory": "呼吸系统",
    "careAdvice": ["保证休息与饮水", "监测体温和症状变化"],
    "visitSignals": ["呼吸困难或胸痛", "持续高热超过 3 天", "意识改变或无法进食"],
    "degraded": false,
    "disclaimer": "本平台为教学演示系统，AI 生成内容仅供参考，不能替代执业医师的诊断与治疗。"
  }
}
```

**常见错误**

| HTTP | 场景 |
| ---: | --- |
| 403 | 非本人问诊 |
| 409 | 状态不允许；轮次/槽位不完整（消息中会列出缺失项） |

> 分析结果会写回问诊单，并追加一条 `messageType=summary` 的 AI 摘要消息。

---

#### 5.2.4 `POST /api/patient/consultations/{id}/submit`

提交医生复核，将问诊单放入所选科室的待处理池。

**权限**：`consultation.use` + 患者本人

**路径参数**：`id` 问诊 ID

**请求体（可省略）**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `departmentId` | integer | 否 | 最终接诊科室；省略时使用 AI 建议科室 |

```json
{"departmentId":1}
```

**响应 200**：`data` 为 `ConsultationDetail`，`consultation.status=pending`。

**前置条件**

- 状态必须为 `in_progress`。
- 必须先完成 `analyze`（红旗场景除外）。
- 正常问诊仍需满足 3 轮 + 2 槽位；红旗场景豁免。
- `departmentId` 必须是启用状态的科室。

**常见错误**

| HTTP | 场景 |
| ---: | --- |
| 400 | 科室不存在或未启用 |
| 403 | 非本人问诊 |
| 409 | 未生成分析、槽位不足、状态已变化（乐观锁冲突） |

---

#### 5.2.5 `POST /api/patient/consultations/{id}/withdraw`

撤回待处理问诊。撤回后进入终态 `closed`，不可恢复。

**权限**：`consultation.use` + 患者本人

**路径参数**：`id` 问诊 ID

**响应 200**：`data` 为 `ConsultationDetail`，`consultation.status=closed`、`closeReason=患者撤回`。

**常见错误**：403 非本人；409 只有 `pending` 状态可以撤回。

---

#### 5.2.6 `GET /api/patient/consultations`

查询本人问诊历史。

**权限**：`consultation.use` + 患者角色

**查询参数**

| 参数 | 类型 | 必填 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| `status` | string | 否 | 全部 | 按状态筛选；传 `all` 等同于全部 |
| `page` | integer | 否 | 1 | 页码 |
| `pageSize` | integer | 否 | 10 | 每页数量，最大 50 |

**响应 200**：`data` 为 `PageResult<ConsultationView>`，按创建时间倒序。

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "items": [
      {
        "id": 21,
        "consultationNo": "C-20261204-ABC123",
        "status": "pending",
        "riskLevel": "low",
        "chiefComplaint": "咳嗽三天，伴咽痛",
        "symptomCategory": "呼吸系统",
        "suggestedDepartmentId": 1,
        "suggestedDepartmentName": "呼吸内科",
        "departmentId": 1,
        "departmentName": "呼吸内科",
        "redFlag": false,
        "createdAt": "2026-12-04T15:00:00",
        "submittedAt": "2026-12-04T15:05:00",
        "disclaimer": "本平台为教学演示系统，AI 生成内容仅供参考，不能替代执业医师的诊断与治疗。"
      }
    ],
    "total": 1,
    "page": 1,
    "pageSize": 10
  }
}
```

---

#### 5.2.7 `GET /api/patient/consultations/{id}`

查看本人问诊详情，包含消息、症状槽位与可执行操作标记。

**权限**：`consultation.use` + 患者本人

**路径参数**：`id` 问诊 ID

**响应 200**：`data` 为 `ConsultationDetail`。

```json
{
  "consultation": {
    "id": 21,
    "consultationNo": "C-20261204-ABC123",
    "status": "in_progress",
    "riskLevel": "low",
    "chiefComplaint": "咳嗽三天，伴咽痛",
    "symptomCategory": "呼吸系统",
    "suggestedDepartmentId": 1,
    "suggestedDepartmentName": "呼吸内科",
    "redFlag": false,
    "createdAt": "2026-12-04T15:00:00",
    "disclaimer": "本平台为教学演示系统，AI 生成内容仅供参考，不能替代执业医师的诊断与治疗。"
  },
  "messages": [
    {
      "id": 1,
      "senderType": "ai",
      "messageType": "text",
      "content": "您好，我是澄明智能问诊助手。请尽量描述症状的部位、持续时间和变化。",
      "sequenceNo": 1,
      "createdAt": "2026-12-04T15:00:01"
    }
  ],
  "symptom": {
    "chiefComplaint": "咳嗽三天，伴咽痛",
    "durationText": "3天",
    "severity": "moderate",
    "accompanyingSymptoms": "咳嗽、咽痛",
    "symptomCategory": "呼吸系统",
    "completion": 43
  },
  "patientMessageCount": 3,
  "maxRounds": 10,
  "canAnalyze": true,
  "canSubmit": false,
  "missingForSubmit": ["请先生成症状分析"]
}
```

**常见错误**：403 非本人；404 不存在。

> `canAnalyze` 与 `canSubmit` 仅用于前端按钮状态，服务端仍会再次校验。`missingForSubmit` 列出当前缺失项。

### 5.3 健康咨询

#### 5.3.1 `POST /api/patient/health-consultations`

发起疾病问答、用药指导或报告解读。

**权限**：`consultation.use` + 患者角色

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `type` | string | 是 | `disease` / `medication` / `report` |
| `question` | string | 是 | 5-1000 个字符 |
| `reportId` | integer | 条件必填 | `type=report` 时必填，且必须是本人报告 |

```json
{"type":"disease","question":"咳嗽三天需要去医院吗？"}
```

**响应 200**：`data` 为 `HealthConsultView`。

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "id": 31,
    "type": "disease",
    "question": "咳嗽三天需要去医院吗？",
    "answer": "根据知识库《上呼吸道感染护理》：……以上为科普内容，不构成诊疗建议。",
    "sourceType": "knowledge",
    "knowledgeId": 1,
    "createdAt": "2026-12-04T16:00:00",
    "degraded": false,
    "disclaimer": "本平台为教学演示系统，AI 生成内容仅供参考，不能替代执业医师的诊断与治疗。"
  }
}
```

**行为说明**

- `disease`：先检索已发布知识；命中时 `sourceType=knowledge`，不调用模型；未命中时调用 AI。
- `medication`：调用 AI，仅提供一般性用药安全原则，不输出个体化剂量。
- `report`：必须提供本人报告；AI 解读成功后会回写报告的 `interpretation`、`interpretedAt`、`interpretedBy`，并将报告状态置为 `interpreted`。
- AI 降级时 `sourceType=fallback`、`degraded=true`，流程不中断。

**常见错误**：400 类型/问题长度/缺少 reportId；404 报告不存在或非本人。

---

#### 5.3.2 `GET /api/patient/health-consultations`

查询本人健康咨询记录。

**权限**：`consultation.use` + 患者角色

**查询参数**

| 参数 | 类型 | 默认 | 说明 |
| --- | --- | --- | --- |
| `page` | integer | 1 | 页码 |
| `pageSize` | integer | 10 | 每页数量，最大 50 |

**响应 200**：`PageResult<HealthConsultView>`，按创建时间倒序。

---

#### 5.3.3 `GET /api/patient/health-consultations/{id}`

查看本人单条健康咨询。

**权限**：`consultation.use` + 患者本人

**响应 200**：`HealthConsultView`。

**常见错误**：404 记录不存在或非本人。

---

### 5.4 健康档案

#### 5.4.1 `GET /api/patient/health-records`

查询本人健康指标记录。

**权限**：`profile.self.manage` + 患者角色

**查询参数**

| 参数 | 类型 | 必填 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| `metricType` | string | 否 | 全部 | 指标类型；`all` 等同全部 |
| `page` | integer | 否 | 1 | 页码 |
| `pageSize` | integer | 否 | 20 | 每页数量，最大 100 |

**响应 200**：`PageResult<HealthRecordView>`，按测量时间倒序。

```json
{
  "items": [
    {
      "id": 21,
      "metricType": "blood_pressure",
      "valueNumeric": 128.0,
      "valueSecondary": 82.0,
      "unit": "mmHg",
      "measuredAt": "2026-12-04T09:00:00",
      "abnormal": false,
      "note": "演示记录"
    }
  ],
  "total": 1,
  "page": 1,
  "pageSize": 20
}
```

---

#### 5.4.2 `POST /api/patient/health-records`

新增一条健康指标。

**权限**：`profile.self.manage` + 患者角色

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `metricType` | string | 是 | 指标类型枚举 |
| `valueNumeric` | number | 是 | 主数值；血压为收缩压 |
| `valueSecondary` | number | 条件必填 | 血压为舒张压，其他指标通常省略 |
| `unit` | string | 否 | 省略时按指标类型补默认单位 |
| `measuredAt` | string(date-time) | 否 | 默认当前时间；不能晚于当前时间 5 分钟以上 |
| `note` | string | 否 | 最多 255 个字符 |

```json
{
  "metricType": "blood_pressure",
  "valueNumeric": 128,
  "valueSecondary": 82,
  "unit": "mmHg",
  "measuredAt": "2026-12-04T09:00:00",
  "note": "演示记录"
}
```

**数值范围**

| 指标 | 主数值范围 | 次数值 | 异常判定 |
| --- | --- | --- | --- |
| `blood_pressure` | 50-300 mmHg | 30-200 mmHg，必填 | 收缩压 ≥140 或 <90，或舒张压 ≥90 或 <60 |
| `blood_glucose` | 1-40 mmol/L | — | <3.9 或 >7.8 |
| `weight` | 2-400 kg | — | 不自动判定 |
| `temperature` | 30-45 ℃ | — | <36.0 或 >37.3 |
| `heart_rate` | 20-250 次/分 | — | <60 或 >100 |
| `other` | ≥0 | — | 不自动判定 |

**响应 200**：新增的 `HealthRecordView`。

**常见错误**：400 类型/范围/时间/备注不合法；403 非患者。

---

#### 5.4.3 `DELETE /api/patient/health-records/{id}`

删除本人健康指标记录。

**权限**：`profile.self.manage` + 患者本人

**响应 200**

```json
{"code":0,"message":"ok"}
```

> 删除为物理删除；记录不存在或非本人时同样返回成功（幂等）。

---

#### 5.4.4 `GET /api/patient/health-records/trends`

查询某一指标的趋势数据，按测量时间升序。

**权限**：`profile.self.manage` + 患者角色

**查询参数**

| 参数 | 类型 | 必填 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| `metricType` | string | 是 | — | 指标类型 |
| `days` | integer | 否 | 30 | 回溯天数，范围 1-365 |

**响应 200**：`TrendPoint[]`。

```json
[
  {
    "measuredAt": "2026-11-28T09:00:00",
    "valueNumeric": 132.0,
    "valueSecondary": 86.0,
    "abnormal": false
  },
  {
    "measuredAt": "2026-12-04T09:00:00",
    "valueNumeric": 128.0,
    "valueSecondary": 82.0,
    "abnormal": false
  }
]
```

**常见错误**：400 指标类型不合法。

---

#### 5.4.5 `GET /api/patient/reports`

查询本人检查报告列表。当前只返回报告元数据与解读结果，暂无文件下载接口。

**权限**：`profile.self.manage` + 患者角色

**响应 200**：`ReportView[]`，按报告日期倒序。

```json
[
  {
    "id": 1,
    "reportType": "血常规",
    "hospital": "演示医院",
    "reportDate": "2026-11-28",
    "interpretation": "白细胞计数轻度升高，建议结合临床症状判断。",
    "interpretedAt": "2026-12-04T16:00:00",
    "status": "interpreted",
    "originalName": "血常规报告_2026-11-28.pdf",
    "mimeType": "application/pdf",
    "fileSize": 1258291
  }
]
```

---

#### 5.4.6 `GET /api/patient/reports/{id}`

查看本人单份检查报告。

**权限**：`profile.self.manage` + 患者本人

**响应 200**：`ReportView`。

**常见错误**：404 报告不存在或非本人。

---

#### 5.4.7 `GET /api/patient/medical-records`

查看本人已发布病历列表。

**权限**：`profile.self.manage` + 患者角色

**响应 200**：`PatientMedicalRecordView[]`，按发布时间倒序。仅返回 `status=published` 的病历。

```json
[
  {
    "id": 10,
    "consultationId": 21,
    "doctorName": "周砚",
    "departmentName": "呼吸内科",
    "chiefComplaint": "咳嗽三天",
    "presentIllness": "咳嗽三天，伴咽痛。",
    "diagnosisOpinion": "考虑上呼吸道感染",
    "medicalAdvice": "多饮水，观察体温变化。",
    "publishedAt": "2026-12-04T16:10:00"
  }
]
```

---

#### 5.4.8 `GET /api/patient/medical-records/{id}`

查看本人单份已发布病历。

**权限**：`profile.self.manage` + 患者本人

**响应 200**：`PatientMedicalRecordView`。

**常见错误**：404 病历不存在、非本人或尚未发布。

---

### 5.5 个人中心

#### 5.5.1 `GET /api/patient/center/favorites`

查询本人收藏。

**权限**：`profile.self.manage` + 患者角色

**查询参数**

| 参数 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `targetType` | string | 否 | `knowledge` / `health_consultation` / `medical_record`；`all` 等同全部 |

**响应 200**：`FavoriteView[]`，按收藏时间倒序。

```json
[
  {
    "id": 1,
    "targetType": "knowledge",
    "targetId": 1,
    "title": "上呼吸道感染护理",
    "subtitle": "咳嗽、发热的居家护理要点",
    "status": "published",
    "available": true,
    "createdAt": "2026-12-04T16:20:00"
  }
]
```

> 知识已下架或删除时，`available=false`、`status=offline/deleted`；前端应显示“内容已下架”。

---

#### 5.5.2 `POST /api/patient/center/favorites`

新增收藏。

**权限**：`profile.self.manage` + 患者角色

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `targetType` | string | 是 | `knowledge` / `health_consultation` / `medical_record` |
| `targetId` | integer | 是 | 收藏对象 ID |

```json
{"targetType":"knowledge","targetId":1}
```

**响应 200**：新建的 `FavoriteView`。

**常见错误**

| HTTP | 场景 |
| ---: | --- |
| 400 | 目标类型不合法 |
| 404 | 收藏对象不存在或不属于本人 |
| 409 | 内容不可收藏（如下架）或已收藏 |

---

#### 5.5.3 `DELETE /api/patient/center/favorites/{id}`

取消收藏。

**权限**：`profile.self.manage` + 患者本人

**响应 200**

```json
{"code":0,"message":"ok"}
```

**常见错误**：404 收藏记录不存在或非本人。

---

#### 5.5.4 `GET /api/patient/center/notifications`

查询站内通知。

**权限**：`profile.self.manage` + 患者角色

**查询参数**

| 参数 | 类型 | 默认 | 说明 |
| --- | --- | --- | --- |
| `unreadOnly` | boolean | false | 是否只返回未读 |
| `page` | integer | 1 | 页码 |
| `pageSize` | integer | 20 | 每页数量，最大 50 |

**响应 200**：`PageResult<NotificationView>`。

```json
{
  "items": [
    {
      "id": 1,
      "type": "doctor_reply",
      "title": "医生已完成回复",
      "content": "您的问诊已完成，病历已发布，可在健康档案中查看。",
      "relatedType": "consultation",
      "relatedId": 21,
      "read": false,
      "createdAt": "2026-12-04T16:10:00"
    }
  ],
  "total": 1,
  "page": 1,
  "pageSize": 20
}
```

---

#### 5.5.5 `POST /api/patient/center/notifications/{id}/read`

标记单条通知为已读。

**权限**：`profile.self.manage` + 患者本人

**响应 200**

```json
{"code":0,"message":"ok"}
```

> 幂等；通知不存在或不属于本人时不报错。

---

#### 5.5.6 `POST /api/patient/center/notifications/read-all`

将本人全部未读通知标记为已读。

**权限**：`profile.self.manage` + 患者角色

**响应 200**

```json
{"code":0,"message":"ok"}
```

---

#### 5.5.7 `GET /api/patient/center/summary`

个人中心汇总数字。

**权限**：`profile.self.manage` + 患者角色

**响应 200**：`PersonalSummary`。

```json
{
  "consultations": 6,
  "healthRecords": 18,
  "reports": 2,
  "favorites": 3,
  "unreadNotifications": 1
}
```

---

#### 5.5.8 `POST /api/patient/center/account/cancel`

注销当前患者账号。注销后历史数据保留，账号资料脱敏，全部会话失效。

**权限**：`profile.self.manage` + 患者本人

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `password` | string | 是 | 当前登录密码 |
| `confirmation` | string | 是 | 必须精确为 `注销账号` |

```json
{"password":"demo1234","confirmation":"注销账号"}
```

**响应 200**

```json
{"code":0,"message":"ok"}
```

**前置条件**：不存在 `pending` / `processing` 状态的问诊单。

**常见错误**：400 密码错误或确认文案不对；409 仍有待处理/处理中问诊。

> 注销后账号状态为 `deleted`，手机号/邮箱清空，昵称与显示名改为“已注销用户”，无法再次登录。

---

## 6. 知识检索（患者 / 医生共用）

### 6.1 `GET /api/knowledge/search`

检索已发布知识。未传关键词时返回最近发布内容。

**权限**：`knowledge.read_published`（患者、医生）

**查询参数**

| 参数 | 类型 | 必填 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| `keyword` | string | 否 | — | 关键词；为空时返回最近发布 |
| `categoryId` | integer | 否 | — | 分类筛选 |
| `limit` | integer | 否 | 5 | 返回数量，最大 20 |

**响应 200**：`KnowledgeSummary[]`。使用 MySQL ngram 全文索引，按相关度倒序；全文检索不可用时自动降级为 `LIKE` 查询。

```json
[
  {
    "id": 1,
    "title": "上呼吸道感染护理",
    "categoryId": 1,
    "categoryName": "呼吸系统",
    "summary": "咳嗽、发热的居家护理要点",
    "status": "published",
    "source": "演示知识库",
    "publishedAt": "2026-12-01T09:00:00",
    "updatedAt": "2026-12-01T09:00:00",
    "score": 4.2
  }
]
```

> 只返回 `status=published` 的内容；`score=0` 表示最近发布列表而非全文相关度。

---

### 6.2 `GET /api/knowledge/categories`

获取启用状态的知识分类。

**权限**：`knowledge.read_published`

**响应 200**：`CategoryView[]`，按 `sortOrder` 升序。

```json
[
  {"id":1,"name":"呼吸系统","sortOrder":1,"status":"active"},
  {"id":2,"name":"心血管系统","sortOrder":2,"status":"active"}
]
```

---

### 6.3 `GET /api/knowledge/{id}`

获取单条已发布知识详情。

**权限**：`knowledge.read_published`

**路径参数**：`id` 知识 ID

**响应 200**：`KnowledgeDetail`。

```json
{
  "id": 1,
  "title": "上呼吸道感染护理",
  "categoryId": 1,
  "categoryName": "呼吸系统",
  "summary": "咳嗽、发热的居家护理要点",
  "content": "……完整科普正文……",
  "keywords": ["咳嗽", "发热", "护理"],
  "source": "演示知识库",
  "status": "published",
  "uploadedBy": 6,
  "uploaderName": "苏蔓",
  "publishedAt": "2026-12-01T09:00:00",
  "createdAt": "2026-12-01T08:50:00",
  "updatedAt": "2026-12-01T09:00:00"
}
```

**常见错误**：404 知识不存在、未发布或已下架。

---

## 7. 医生端

### 7.1 工作台

#### 7.1.1 `GET /api/doctor/workbench/stats`

工作台统计。

**权限**：`consultation.process` + 医生角色（必须绑定科室）

**响应 200**：`WorkbenchStats`。

```json
{
  "pending": 5,
  "highRiskPending": 1,
  "processing": 1,
  "todayCompleted": 3,
  "todayAccepted": 4
}
```

---

#### 7.1.2 `GET /api/doctor/workbench/pending`

本科室待处理问诊列表。

**权限**：`consultation.process` + 医生角色

**查询参数**

| 参数 | 类型 | 默认 | 说明 |
| --- | --- | --- | --- |
| `risk` | string | 全部 | `low` / `medium` / `high`；`all` 等同全部 |
| `page` | integer | 1 | 页码 |
| `pageSize` | integer | 20 | 每页数量，最大 50 |

**响应 200**：`PageResult<WorkQueueItem>`，高风险优先，其次按提交时间升序。

```json
{
  "items": [
    {
      "id": 21,
      "consultationNo": "C-20261204-ABC123",
      "patientId": 10,
      "patientName": "林知夏",
      "patientAge": 31,
      "patientGender": "female",
      "chiefComplaint": "咳嗽三天，伴咽痛",
      "riskLevel": "low",
      "urgency": "2-3 天内门诊",
      "symptomCategory": "呼吸系统",
      "status": "pending",
      "submittedAt": "2026-12-04T15:05:00"
    }
  ],
  "total": 1,
  "page": 1,
  "pageSize": 20
}
```

---

#### 7.1.3 `GET /api/doctor/workbench/processing`

本人处理中的问诊列表。

**权限**：`consultation.process` + 医生角色

**响应 200**：`WorkQueueItem[]`，按接诊时间升序。

---

#### 7.1.4 `GET /api/doctor/consultations/{id}`

医生查看问诊详情。

**权限**：`consultation.process` + 医生角色

**数据范围**

| 问诊状态 | 可见内容 |
| --- | --- |
| `pending` | 本科室医生可看摘要，`messages` 为空 |
| `processing` / `completed` / `closed` | 仅接诊医生可看完整对话 |
| `draft` / `in_progress` | 不可见 |

**响应 200**：`ConsultationDetail`。

**常见错误**：403 非本科室/非接诊医生；404 不存在。

---

#### 7.1.5 `POST /api/doctor/consultations/{id}/accept`

医生接诊，抢单锁定。

**权限**：`consultation.process` + 医生角色

**前置条件**

- 医生工作状态为 `online`。
- 问诊状态为 `pending`。
- 问诊科室与医生科室一致。

**响应 200**：`ConsultationDetail`，状态为 `processing`，患者会收到“医生已接诊”通知。

**常见错误**

| HTTP | 场景 |
| ---: | --- |
| 403 | 跨科室接诊 |
| 404 | 问诊不存在 |
| 409 | 医生离线、已被其他医生接诊、状态已变化 |

> 接诊使用数据库条件更新 `WHERE status='pending'`，并发下只有一次成功，另一侧返回 409。

---

### 7.2 辅助诊断

#### 7.2.1 `GET /api/doctor/consultations/{id}/diagnosis`

生成医生辅助诊断建议、相似病例与知识检索结果。

**权限**：`consultation.process` + 仅接诊医生

**前置条件**：问诊状态为 `processing` 或 `completed`，且 `doctorId` 为当前医生。

**响应 200**：`DiagnosisView`。

```json
{
  "consultationId": 21,
  "aiSuggestion": "辅助诊断提示：结合咳嗽、咽痛、低热，需重点排除常见急症与危险因素。本建议仅用于医生参考。",
  "degraded": false,
  "similarCases": [
    {
      "id": 1,
      "caseNo": "CASE-001",
      "patientAge": 32,
      "patientGender": "female",
      "chiefComplaint": "咳嗽、咽痛三天",
      "keySymptoms": "咳嗽、咽痛、低热",
      "diagnosis": "上呼吸道感染",
      "similarityScore": 88.5,
      "rank": 1
    }
  ],
  "knowledge": [
    {
      "id": 1,
      "title": "上呼吸道感染护理",
      "categoryId": 1,
      "categoryName": "呼吸系统",
      "summary": "咳嗽、发热的居家护理要点",
      "status": "published",
      "source": "演示知识库",
      "score": 4.2
    }
  ],
  "disclaimer": "本平台为教学演示系统，AI 生成内容仅供参考，不能替代执业医师的诊断与治疗。"
}
```

**行为说明**

- 首次调用会计算相似病例并写入 `consultation_similar_case` 快照；后续直接复用快照。
- 相似病例按全文相关度计算，限制 5 条。
- AI 不可用时返回演示建议并标记 `degraded=true`。

**常见错误**：403 非接诊医生；409 未接诊；404 不存在。

---

### 7.3 病历管理

#### 7.3.1 `GET /api/doctor/consultations/{consultationId}/record`

查询该问诊的病历。

**权限**：`consultation.process` + 接诊医生

**路径参数**：`consultationId` 问诊 ID

**响应 200**

- 已存在病历：`data` 为 `DoctorMedicalRecordView`。
- 尚无病历：`data` 省略（`{"code":0,"message":"ok"}`）。

```json
{
  "id": 10,
  "consultationId": 21,
  "patientId": 10,
  "doctorId": 2,
  "doctorName": "周砚",
  "departmentName": "呼吸内科",
  "chiefComplaint": "咳嗽三天",
  "presentIllness": "咳嗽三天，伴咽痛，无发热。",
  "diagnosisOpinion": "考虑上呼吸道感染",
  "medicalAdvice": "多饮水，观察体温变化。",
  "status": "draft",
  "version": 1,
  "createdAt": "2026-12-04T16:00:00",
  "updatedAt": "2026-12-04T16:00:00"
}
```

**常见错误**：403 非接诊医生，或问诊不在 `processing` / `completed` 状态。

---

#### 7.3.2 `POST /api/doctor/consultations/{consultationId}/record/draft`

使用 AI 生成病历草稿。草稿不会自动保存。

**权限**：`consultation.process` + 接诊医生

**前置条件**：问诊状态为 `processing`。

**响应 200**：`RecordDraft`。

```json
{
  "chiefComplaint": "咳嗽三天",
  "presentIllness": "咳嗽三天，伴咽痛。起病经过及伴随症状详见问诊记录。",
  "diagnosisOpinion": "结合现有资料考虑相关疾病可能，具体诊断需结合查体与辅助检查。",
  "medicalAdvice": "注意休息与补水；如症状加重请及时复诊。",
  "degraded": false
}
```

**常见错误**：403 非接诊医生；409 非处理中问诊。

---

#### 7.3.3 `PUT /api/doctor/consultations/{consultationId}/record`

保存病历草稿，或保存并发布病历。

**权限**：`consultation.process` + 接诊医生

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `chiefComplaint` | string | 是 | 2-500 个字符 |
| `presentIllness` | string | 是 | 10-5000 个字符 |
| `diagnosisOpinion` | string | 是 | 5-2000 个字符 |
| `medicalAdvice` | string | 是 | 5-2000 个字符 |
| `action` | string | 否 | `save` / `publish`，默认 `save` |
| `version` | integer | 否 | 乐观锁版本；传入时必须与当前版本一致 |

```json
{
  "chiefComplaint": "咳嗽三天",
  "presentIllness": "咳嗽三天，伴咽痛，无发热。",
  "diagnosisOpinion": "考虑上呼吸道感染",
  "medicalAdvice": "多饮水，观察体温变化。",
  "action": "publish",
  "version": 1
}
```

**响应 200**：`DoctorMedicalRecordView`。

**行为说明**

- 一问诊只允许一份病历；首次保存时创建。
- `action=publish` 会将病历置为 `published`，同时把问诊置为 `completed`，写入状态日志，并向患者发送“医生已完成回复”通知。
- 已发布病历不可直接修改；尝试修改返回 409。
- 每次保存都会写入 `medical_record_history`。

**常见错误**

| HTTP | 场景 |
| ---: | --- |
| 400 | 字段长度不合法、action 不合法 |
| 403 | 非接诊医生 |
| 409 | 病历已发布、版本冲突、问诊状态已变化 |

---

#### 7.3.4 `GET /api/doctor/consultations/{consultationId}/record/history`

查询病历修改历史。

**权限**：`consultation.process` + 接诊医生

**响应 200**：`RecordHistoryView[]`，按修改时间倒序。

```json
[
  {
    "id": 2,
    "changedBy": 2,
    "changedByName": "周砚",
    "changeSummary": "保存并发布病历",
    "createdAt": "2026-12-04T16:10:00"
  }
]
```

> 历史接口只返回修改摘要，不返回完整前后快照；快照保存在数据库 JSON 列中。尚无病历时返回空数组。

---

### 7.4 医生个人设置

#### 7.4.1 `GET /api/doctor/settings/profile`

查看医生资料。

**权限**：`profile.self.manage` + 医生角色

**响应 200**：`DoctorProfileView`。

```json
{
  "userId": 2,
  "username": "doctor@demo",
  "realName": "周砚",
  "title": "副主任医师",
  "introduction": "呼吸内科常见病诊治",
  "departmentId": 1,
  "departmentName": "呼吸内科",
  "workStatus": "online",
  "phone": "13800000002",
  "email": "doctor@demo.local"
}
```

---

#### 7.4.2 `PUT /api/doctor/settings/profile`

更新医生资料。科室由管理端维护，此处只读。

**权限**：`profile.self.manage` + 医生角色

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `realName` | string | 是 | 2-64 个字符 |
| `title` | string | 是 | 2-64 个字符 |
| `introduction` | string | 否 | 最多 500 个字符 |
| `phone` | string | 否 | 11 位手机号，不能重复 |
| `email` | string | 否 | 邮箱格式 |

**响应 200**：更新后的 `DoctorProfileView`。

**常见错误**：400 格式不合法；409 手机号已被其他账号使用。

---

#### 7.4.3 `PUT /api/doctor/settings/work-status`

切换接诊状态。离线时不能接诊新问诊。

**权限**：`profile.self.manage` + 医生角色

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `status` | string | 是 | `online` / `offline` |

```json
{"status":"offline"}
```

**响应 200**：更新后的 `DoctorProfileView`。

**常见错误**：400 状态不合法；403 非医生。

---

#### 7.4.4 `GET /api/doctor/settings/departments`

获取启用科室列表，用于资料展示或筛选。

**权限**：`profile.self.manage` + 医生角色

**响应 200**：`DepartmentView[]`。

```json
[
  {"id":1,"code":"respiratory","name":"呼吸内科"},
  {"id":2,"code":"cardiology","name":"心血管内科"}
]
```

## 8. 管理端

### 8.1 数据看板

#### 8.1.1 `GET /api/admin/dashboard/overview`

查看平台核心指标、趋势、分布、医生排行与平台状态。

**权限**：`admin.dashboard.view`（超级管理员、内容管理员）

**查询参数**

| 参数 | 类型 | 默认 | 说明 |
| --- | --- | --- | --- |
| `days` | integer | 7 | 统计范围；仅 `30` 按 30 天处理，其他值按 7 天处理 |

**响应 200**：`DashboardView`。

```json
{
  "metrics": {
    "todayConsultations": 12,
    "pending": 4,
    "completed": 20,
    "completionRate": 80.0,
    "aiCallsToday": 10,
    "degradedRate": 20.0,
    "avgLatencyMs": 1200,
    "onlineDoctors": 3,
    "publishedKnowledge": 20,
    "newPatients": 5
  },
  "trends": [
    {"date":"2026-12-03","consultations":8,"aiCalls":6,"completed":7},
    {"date":"2026-12-04","consultations":12,"aiCalls":10,"completed":9}
  ],
  "distributions": [
    {"name":"呼吸系统","value":9}
  ],
  "doctorRanking": [
    {"doctorId":2,"name":"周砚","department":"呼吸内科","completed":8}
  ],
  "platformStatus": {
    "highRiskPending": 1,
    "overduePending": 1,
    "openBadCases": 2,
    "demoMode": false,
    "aiProvider": "mock"
  },
  "rangeDays": 7
}
```

**口径说明**

- `completionRate`：`completed / 已提交问诊（pending+processing+completed+closed）`，百分比，保留 1 位小数。
- `degradedRate`：降级调用 / 总调用，百分比；降级调用不计入成功率。
- `trends` 会补齐缺失日期，保证返回 `rangeDays` 条。
- `overduePending` 使用系统配置 `consultation.pending_timeout_hours`，默认 72 小时。

---

### 8.2 用户管理

#### 8.2.1 `GET /api/admin/users`

分页查询患者、医生、管理员。

**权限**：`admin.user.manage`（超级管理员）

**查询参数**

| 参数 | 类型 | 默认 | 说明 |
| --- | --- | --- | --- |
| `role` | string | 全部 | `patient` / `doctor` / `admin`；`all` 等同全部 |
| `keyword` | string | — | 匹配账号、显示名、手机号 |
| `status` | string | 未删除 | `active` / `disabled` / `deleted`；不传时排除 `deleted` |
| `page` | integer | 1 | 页码 |
| `pageSize` | integer | 20 | 每页数量，最大 100 |

**响应 200**：`PageResult<AdminUserView>`，按创建时间倒序。

```json
{
  "items": [
    {
      "id": 2,
      "username": "doctor@demo",
      "displayName": "周砚",
      "roleType": "doctor",
      "status": "active",
      "phone": "13800000002",
      "email": "doctor@demo.local",
      "departmentId": 1,
      "departmentName": "呼吸内科",
      "title": "副主任医师",
      "workStatus": "online",
      "lastLoginAt": "2026-12-04T08:30:00",
      "createdAt": "2026-09-05T09:00:00",
      "consultationCount": 0,
      "medicalRecordCount": 3
    }
  ],
  "total": 1,
  "page": 1,
  "pageSize": 20
}
```

---

#### 8.2.2 `GET /api/admin/users/{id}`

查看单个用户详情。

**权限**：`admin.user.manage`

**响应 200**：`AdminUserView`。

**常见错误**：404 用户不存在。

---

#### 8.2.3 `POST /api/admin/users/staff`

创建医生或管理员账号。

**权限**：`admin.user.manage`

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `role` | string | 是 | `doctor` / `admin`；`admin` 创建为内容管理员 `admin_content` |
| `username` | string | 是 | 3-64 位字母、数字或 `_ . @ -`，唯一 |
| `password` | string | 是 | 8-64 位，含字母和数字 |
| `realName` | string | 是 | 2-64 个字符 |
| `departmentId` | integer | 医生必填 | 必须是启用科室 |
| `title` | string | 医生必填 | 2-64 个字符 |
| `introduction` | string | 否 | 最多 500 个字符 |
| `phone` | string | 否 | 11 位手机号，唯一 |
| `email` | string | 否 | 邮箱格式 |

```json
{
  "role": "doctor",
  "username": "newdoctor@demo",
  "password": "Newdoc123",
  "realName": "演示医生",
  "departmentId": 1,
  "title": "住院医师",
  "introduction": "演示账号",
  "phone": "",
  "email": ""
}
```

**响应 200**：新建的 `AdminUserView`。

**常见错误**

| HTTP | 场景 |
| ---: | --- |
| 400 | 角色不合法、账号/密码/姓名/手机号/邮箱格式不合法、医生未绑定有效科室、职称不合法 |
| 409 | 账号或手机号已存在 |

---

#### 8.2.4 `PUT /api/admin/users/{id}/status`

启用或禁用账号。

**权限**：`admin.user.manage`

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `status` | string | 是 | `active` / `disabled` |

```json
{"status":"disabled"}
```

**响应 200**：更新后的 `AdminUserView`。

**行为说明**

- 禁用后该账号全部会话立即失效。
- 禁用患者时，其 `draft` / `in_progress` / `pending` 问诊自动关闭。
- 禁用医生时，如果仍有 `processing` 问诊则拒绝。
- 不能修改自己的状态。
- 已注销账号不能变更状态。

**常见错误**：400 状态不合法；404 用户不存在；409 自己/已注销/医生仍有处理中问诊/医生未绑定科室不能启用。

---

#### 8.2.5 `POST /api/admin/users/{id}/reset-password`

重置账号为临时密码，并撤销该账号全部会话。

**权限**：`admin.user.manage`

**响应 200**：`PasswordResetResult`。

```json
{
  "username": "newdoctor@demo",
  "temporaryPassword": "TmAb3xY9kL"
}
```

> 临时密码为 10 位，满足字母+数字规则。请通过安全渠道转交，不要写入日志或提交到仓库。

**常见错误**：404 用户不存在；409 不能重置自己的密码、账号已注销。

---

#### 8.2.6 `PUT /api/admin/users/{id}/department`

调整医生所属科室。

**权限**：`admin.user.manage`

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `departmentId` | integer | 是 | 启用状态的科室 ID |

```json
{"departmentId":2}
```

**响应 200**：更新后的 `AdminUserView`。

**常见错误**：404 用户不存在；400 非医生账号、科室无效；409 账号已注销。

---

### 8.3 知识库管理

#### 8.3.1 `GET /api/admin/knowledge`

分页查询知识内容。

**权限**：`admin.knowledge.manage`（超级管理员、内容管理员）

**查询参数**

| 参数 | 类型 | 默认 | 说明 |
| --- | --- | --- | --- |
| `keyword` | string | — | 匹配标题、摘要 |
| `status` | string | 未删除 | 知识状态；不传时排除 `deleted` |
| `categoryId` | integer | — | 分类筛选 |
| `page` | integer | 1 | 页码 |
| `pageSize` | integer | 20 | 每页数量，最大 100 |

**响应 200**：`PageResult<KnowledgeSummary>`，按更新时间倒序。

---

#### 8.3.2 `GET /api/admin/knowledge/categories`

获取全部分类，包括停用分类。

**权限**：`admin.knowledge.manage`

**响应 200**：`CategoryView[]`。

---

#### 8.3.3 `POST /api/admin/knowledge/categories`

新增知识分类。

**权限**：`admin.knowledge.manage`

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `name` | string | 是 | 2-64 个字符，唯一 |
| `sortOrder` | integer | 否 | 排序值，默认 0 |

```json
{"name":"呼吸系统","sortOrder":1}
```

**响应 200**：新建的 `CategoryView`。

**常见错误**：400 名称长度不合法；409 分类名称已存在。

---

#### 8.3.4 `PUT /api/admin/knowledge/categories/{id}`

更新分类名称与排序。

**权限**：`admin.knowledge.manage`

**路径参数**：`id` 分类 ID

**请求体**：同新增分类。

**响应 200**：更新后的 `CategoryView`。

**常见错误**：400 名称不合法；404 分类不存在；409 名称重复。

> 当前实现只更新名称与排序，并将状态置为 `active`；分类停用能力未单独开放接口。

---

#### 8.3.5 `DELETE /api/admin/knowledge/categories/{id}`

删除分类。分类下仍有知识内容时拒绝。

**权限**：`admin.knowledge.manage`

**响应 200**

```json
{"code":0,"message":"ok"}
```

**常见错误**：409 分类下仍有知识内容。

---

#### 8.3.6 `GET /api/admin/knowledge/{id}`

查看任意状态的知识详情（包括待审核、已驳回、已下架、已删除）。

**权限**：`admin.knowledge.manage`

**响应 200**：`KnowledgeDetail`。

**常见错误**：404 不存在。

---

#### 8.3.7 `POST /api/admin/knowledge`

创建知识内容，创建后状态为 `pending`。

**权限**：`admin.knowledge.manage`

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `title` | string | 是 | 4-255 个字符 |
| `categoryId` | integer | 是 | 启用状态的分类 |
| `summary` | string | 否 | 为空时自动截取正文前 120 字符 |
| `content` | string | 是 | 至少 20 个字符 |
| `keywords` | string[] | 否 | 最多 10 个 |
| `source` | string | 否 | 来源说明 |

```json
{
  "title": "上呼吸道感染护理",
  "categoryId": 1,
  "summary": "咳嗽、发热的居家护理要点",
  "content": "这是一段用于演示的知识正文，内容为虚构科普信息。",
  "keywords": ["咳嗽", "发热", "护理"],
  "source": "演示知识库"
}
```

**响应 200**：新建的 `KnowledgeDetail`，`status=pending`。

**常见错误**：400 标题/正文/分类/关键词不合法。

> 当前版本通过 JSON 录入正文；PDF/DOCX/TXT 上传解析接口尚未实现，详见第 10 节。

---

#### 8.3.8 `PUT /api/admin/knowledge/{id}`

更新知识内容。更新后状态重置为 `pending`，需要重新审核。

**权限**：`admin.knowledge.manage`

**请求体**：同创建知识。

**响应 200**：更新后的 `KnowledgeDetail`。

**行为说明**

- 更新会清空审核人、驳回原因与发布时间，并置为 `pending`。
- 已删除内容不可更新。

**常见错误**：400 字段不合法；404 不存在或已删除。

---

#### 8.3.9 `POST /api/admin/knowledge/{id}/review`

审核、驳回、下架或重新提交知识。

**权限**：`admin.knowledge.manage`

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `action` | string | 是 | `approve` / `reject` / `offline` / `resubmit` |
| `reason` | string | 驳回必填 | 驳回原因；下架时可填 |

```json
{"action":"approve"}
```

**动作与状态约束**

| action | 允许的当前状态 | 目标状态 | 说明 |
| --- | --- | --- | --- |
| `approve` | `pending` | `published` | 记录审核人，设置发布时间 |
| `reject` | `pending` | `rejected` | 必须填写原因 |
| `offline` | `published` | `offline` | 立即从检索集合移除 |
| `resubmit` | `rejected` / `offline` | `pending` | 清空审核信息，重新进入待审核 |

**响应 200**：更新后的 `KnowledgeDetail`。

**常见错误**：400 动作不合法、驳回原因为空、当前状态不允许；404 不存在。

---

#### 8.3.10 `DELETE /api/admin/knowledge/{id}`

软删除知识内容。

**权限**：`admin.knowledge.manage`

**响应 200**

```json
{"code":0,"message":"ok"}
```

> 只更新 `status=deleted` 与 `deleted_at`，不物理删除；已收藏内容会显示不可用。

**常见错误**：404 不存在或已删除。

---

### 8.4 模型监控

#### 8.4.1 `GET /api/admin/monitor/overview`

查看模型调用概览与告警。

**权限**：`admin.monitor.view`（超级管理员）

**查询参数**

| 参数 | 类型 | 默认 | 说明 |
| --- | --- | --- | --- |
| `days` | integer | 7 | 统计范围；仅 `30` 按 30 天处理，其他值按 7 天处理 |

**响应 200**：`MonitorMetrics`。

```json
{
  "totalCalls": 100,
  "successCalls": 91,
  "failedCalls": 4,
  "degradedCalls": 5,
  "successRate": 95.8,
  "failureRate": 4.2,
  "degradedRate": 5.0,
  "avgLatencyMs": 850,
  "todayCalls": 10,
  "alertMessage": "失败率 4.2% 已超过阈值 3.0%"
}
```

**口径说明**

- `successRate = success / (success + failed)`，**降级调用不计入**。
- `failureRate = failed / (success + failed)`。
- `degradedRate = degraded / totalCalls`。
- `alertMessage` 仅在失败率或平均耗时超过模型配置阈值时返回，否则省略。

---

#### 8.4.2 `GET /api/admin/monitor/calls`

分页查询模型调用记录。

**权限**：`admin.monitor.view`

**查询参数**

| 参数 | 类型 | 默认 | 说明 |
| --- | --- | --- | --- |
| `scene` | string | 全部 | 业务场景，如 `consultation`、`health_consultation`、`diagnosis`、`medical_record` |
| `status` | string | 全部 | `success` / `failed` / `degraded` |
| `page` | integer | 1 | 页码 |
| `pageSize` | integer | 20 | 每页数量，最大 100 |

**响应 200**：`PageResult<CallLogView>`，按开始时间倒序。

```json
{
  "items": [
    {
      "id": 101,
      "scene": "consultation",
      "taskType": "consultation_analysis",
      "modelName": "mock-demo",
      "startedAt": "2026-12-04T16:00:00",
      "latencyMs": 320,
      "status": "success",
      "degraded": false,
      "totalTokens": 860,
      "bizType": "consultation",
      "bizId": 21
    }
  ],
  "total": 1,
  "page": 1,
  "pageSize": 20
}
```

---

#### 8.4.3 `GET /api/admin/monitor/calls/{id}`

查看单次调用详情，包括脱敏输入/输出摘要。

**权限**：`admin.monitor.view`

**响应 200**：`CallLogDetail`。

```json
{
  "id": 101,
  "scene": "consultation",
  "taskType": "consultation_analysis",
  "modelName": "mock-demo",
  "startedAt": "2026-12-04T16:00:00",
  "finishedAt": "2026-12-04T16:00:00.320",
  "latencyMs": 320,
  "status": "success",
  "degraded": false,
  "promptTokens": 600,
  "completionTokens": 260,
  "totalTokens": 860,
  "bizType": "consultation",
  "bizId": 21,
  "inputDigest": "请基于以下问诊信息生成结构化症状分析……",
  "outputDigest": "症状摘要：咳嗽三天……"
}
```

> `inputDigest` / `outputDigest` 为截断后的脱敏摘要，不返回完整对话或敏感个人信息。

**常见错误**：404 调用记录不存在。

---

#### 8.4.4 `GET /api/admin/monitor/sample`

随机抽取未评分的成功调用，供人工质量评分。

**权限**：`admin.monitor.view`

**响应 200**：`CallLogView[]`，数量取系统配置 `ai.quality_sample_size`，默认 5，最大 20。

---

#### 8.4.5 `POST /api/admin/monitor/calls/{id}/review`

对调用记录进行人工质量评分；同一调用重复评分会覆盖旧评分。

**权限**：`admin.monitor.view`

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `score` | integer | 是 | 1-5 |
| `comment` | string | 否 | 最多 512 个字符 |

```json
{"score":4,"comment":"结构完整，建议再补充复诊指征。"}
```

**响应 200**

```json
{"code":0,"message":"ok"}
```

**常见错误**：400 分数/评语不合法；404 调用记录不存在。

---

#### 8.4.6 `GET /api/admin/monitor/quality`

分页查询质量评分记录。

**权限**：`admin.monitor.view`

**查询参数**：`page` 默认 1，`pageSize` 默认 20，最大 100。

**响应 200**：`PageResult<QualityReviewView>`，按评分时间倒序。

---

#### 8.4.7 `GET /api/admin/monitor/bad-cases`

分页查询坏例库。

**权限**：`admin.monitor.view`

**查询参数**

| 参数 | 类型 | 默认 | 说明 |
| --- | --- | --- | --- |
| `status` | string | 全部 | `open` / `resolved` |
| `page` | integer | 1 | 页码 |
| `pageSize` | integer | 20 | 每页数量，最大 100 |

**响应 200**：`PageResult<BadCaseView>`。

---

#### 8.4.8 `POST /api/admin/monitor/bad-cases`

把某次调用标记为坏例。

**权限**：`admin.monitor.view`

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `callLogId` | integer | 是 | 调用记录 ID |
| `issue` | string | 是 | 问题描述，5-512 个字符 |

```json
{"callLogId":101,"issue":"输出缺少风险提示，结构不完整。"}
```

**响应 200**

```json
{"code":0,"message":"ok"}
```

**常见错误**：400 参数/描述不合法；404 调用记录不存在。

---

#### 8.4.9 `POST /api/admin/monitor/bad-cases/{id}/resolve`

将坏例标记为已解决。

**权限**：`admin.monitor.view`

**响应 200**

```json
{"code":0,"message":"ok"}
```

**常见错误**：409 坏例不存在或已处理。

---

### 8.5 系统设置

#### 8.5.1 `GET /api/admin/settings/configs`

获取全部系统配置。

**权限**：`admin.settings.manage`（超级管理员）

**响应 200**：`ConfigItem[]`。

```json
[
  {
    "id": 1,
    "group": "consultation",
    "key": "consultation.max_rounds",
    "value": "10",
    "valueType": "int",
    "description": "单次问诊最大轮数",
    "updatedBy": 1,
    "updatedAt": "2026-12-04T08:00:00"
  }
]
```

---

#### 8.5.2 `PUT /api/admin/settings/configs/{key}`

更新指定配置项。配置修改后对后续请求立即生效。

**权限**：`admin.settings.manage`

**路径参数**：`key` 配置键，如 `consultation.max_rounds`

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `value` | string | 是 | 按配置的 `valueType` 校验 |

```json
{"value":"12"}
```

**类型校验**

| valueType | 规则 |
| --- | --- |
| `int` | 必须为整数且 ≥0 |
| `decimal` | 必须为合法数字 |
| `boolean` | `true` / `false`（大小写不敏感） |
| `string` | 长度 ≤2000 |
| `json` | 当前不做结构校验 |

**响应 200**：更新后的 `ConfigItem`。

**常见错误**：400 值类型不合法；404 配置项不存在。

---

#### 8.5.3 `GET /api/admin/settings/roles`

获取角色及其权限编码。

**权限**：`admin.settings.manage`

**响应 200**：`RolePermissionView[]`。

```json
[
  {
    "id": 1,
    "code": "patient",
    "name": "患者",
    "permissions": ["consultation.use", "knowledge.read_published", "profile.self.manage"]
  }
]
```

---

#### 8.5.4 `GET /api/admin/settings/permissions`

获取全部权限点。

**权限**：`admin.settings.manage`

**响应 200**：`PermissionItem[]`。

```json
[
  {
    "code": "consultation.use",
    "name": "使用智能问诊",
    "resource": "consultation",
    "action": "use"
  }
]
```

---

#### 8.5.5 `PUT /api/admin/settings/roles/{code}/permissions`

覆盖某个角色的权限集合。

**权限**：`admin.settings.manage`

**路径参数**：`code` 角色编码，如 `patient`、`doctor`、`admin_super`、`admin_content`

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `permissions` | string[] | 是 | 完整权限编码列表；会覆盖原有集合 |

```json
{
  "permissions": ["consultation.use", "knowledge.read_published", "profile.self.manage"]
}
```

**响应 200**：更新后的 `RolePermissionView`。

**基础权限保护**

| 角色 | 必须保留的权限 |
| --- | --- |
| `patient` | `consultation.use`、`knowledge.read_published`、`profile.self.manage` |
| `doctor` | `consultation.process`、`knowledge.read_published`、`profile.self.manage` |
| `admin_super` | 全部 `admin.*` 权限 |

**常见错误**：400 权限列表为空或存在无效编码；404 角色不存在；409 缺少基础权限。

---

#### 8.5.6 `GET /api/admin/settings/models`

获取模型配置列表。

**权限**：`admin.settings.manage`

**响应 200**：`ModelConfigView[]`。

```json
[
  {
    "id": 1,
    "provider": "mock",
    "modelName": "mock-demo",
    "defaultModel": true,
    "timeoutMs": 5000,
    "temperature": 0.4,
    "maxTokens": 1200,
    "failRateThreshold": 3.0,
    "latencyThresholdMs": 5000,
    "status": "active"
  }
]
```

---

#### 8.5.7 `PUT /api/admin/settings/models/{id}`

更新模型参数。字段为 `null` 时保持原值。

**权限**：`admin.settings.manage`

**请求体**

| 字段 | 类型 | 必填 | 范围 |
| --- | --- | --- | --- |
| `timeoutMs` | integer | 否 | 1000-120000 |
| `temperature` | number | 否 | 0-2 |
| `maxTokens` | integer | 否 | 100-8000 |
| `failRateThreshold` | number | 否 | 0-100 |
| `latencyThresholdMs` | integer | 否 | 100-120000 |

```json
{
  "timeoutMs": 5000,
  "temperature": 0.4,
  "maxTokens": 1200,
  "failRateThreshold": 3.0,
  "latencyThresholdMs": 5000
}
```

**响应 200**

```json
{"code":0,"message":"ok"}
```

**常见错误**：400 参数超出范围；404 模型配置不存在。

---

#### 8.5.8 `PUT /api/admin/settings/demo-mode`

手动切换演示模式。

**权限**：`admin.settings.manage`

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `enabled` | boolean | 是 | 是否开启演示模式 |

```json
{"enabled":true}
```

**响应 200**：更新后的 `demo.mode` 配置项 `ConfigItem`。

> 演示模式写入系统配置 `demo.mode`；看板与演示数据状态会读取该值。

---

### 8.6 审计日志

#### 8.6.1 `GET /api/admin/audit-logs`

分页查询管理员关键操作日志。

**权限**：`admin.audit.view`（超级管理员、内容管理员）

**查询参数**

| 参数 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `actorId` | integer | 否 | 操作人 ID |
| `action` | string | 否 | 动作编码模糊匹配，如 `knowledge.approve` |
| `from` | string(date-time) | 否 | 开始时间，ISO-8601，如 `2026-12-01T00:00:00` |
| `to` | string(date-time) | 否 | 结束时间 |
| `page` | integer | 否 | 页码，默认 1 |
| `pageSize` | integer | 否 | 每页数量，默认 20，最大 100 |

**响应 200**：`PageResult<AuditLogView>`，按操作时间倒序。

```json
{
  "items": [
    {
      "id": 1,
      "actorId": 1,
      "actorName": "陈默",
      "action": "knowledge.approve",
      "targetType": "knowledge_item",
      "targetId": 4,
      "beforeSummary": "{\"status\":\"pending\"}",
      "afterSummary": "{\"status\":\"published\"}",
      "resultStatus": "success",
      "ip": "127.0.0.1",
      "createdAt": "2026-12-04T09:42:00"
    }
  ],
  "total": 1,
  "page": 1,
  "pageSize": 20
}
```

> 审计日志不记录密码、Token、完整对话等敏感内容；`beforeSummary` / `afterSummary` 为 JSON 字符串。

---

## 9. 数据模型

> 以下为响应模型字段说明。值为 `null` 的字段默认省略。请求模型已在各接口中列出。

### 9.1 通用

#### `ApiResponse<T>`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `code` | integer | 0 成功，否则与 HTTP 状态码一致 |
| `message` | string | 提示信息 |
| `data` | T | 业务数据，空响应时省略 |

#### `PageResult<T>`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `items` | T[] | 当前页数据 |
| `total` | integer | 总数 |
| `page` | integer | 当前页 |
| `pageSize` | integer | 每页数量 |

---

### 9.2 认证与用户

#### `UserView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 用户 ID |
| `username` | string | 登录账号 |
| `displayName` | string | 显示名 |
| `roleType` | string | `patient` / `doctor` / `admin` |
| `phone` | string | 手机号 |
| `email` | string | 邮箱 |
| `status` | string | `active` / `disabled` / `deleted` |
| `departmentId` | integer | 医生所属科室；非医生省略 |
| `departmentName` | string | 科室名称 |
| `permissions` | string[] | 权限编码集合 |

#### `LoginResponse`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `token` | string | Bearer Token |
| `expiresAt` | string(date-time) | 过期时间 |
| `user` | `UserView` | 当前用户 |

#### `PatientProfileView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `userId` | integer | 患者账号 ID |
| `username` | string | 登录账号 |
| `displayName` | string | 账号显示名 |
| `nickname` | string | 资料昵称 |
| `gender` | string | `female` / `male` / `other` / `unknown` |
| `birthDate` | string(date) | 出生日期 |
| `age` | integer | 由出生日期计算 |
| `heightCm` | number | 身高（厘米） |
| `weightKg` | number | 体重（千克） |
| `allergyHistory` | string | 过敏史 |
| `pastMedicalHistory` | string | 既往病史 |
| `phone` | string | 手机号 |
| `email` | string | 邮箱 |

#### `AdminUserView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 用户 ID |
| `username` | string | 登录账号 |
| `displayName` | string | 显示名 |
| `roleType` | string | `patient` / `doctor` / `admin` |
| `status` | string | `active` / `disabled` / `deleted` |
| `phone` | string | 手机号 |
| `email` | string | 邮箱 |
| `departmentId` | integer | 医生科室 |
| `departmentName` | string | 科室名称 |
| `title` | string | 医生职称 |
| `workStatus` | string | `online` / `offline` |
| `lastLoginAt` | string(date-time) | 最后登录时间 |
| `createdAt` | string(date-time) | 创建时间 |
| `consultationCount` | integer | 作为患者的问诊总数 |
| `medicalRecordCount` | integer | 作为医生发布的病历数 |

#### `PasswordResetResult`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `username` | string | 账号 |
| `temporaryPassword` | string | 10 位临时密码 |

---

### 9.3 问诊

#### `ConsultationView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 问诊 ID |
| `consultationNo` | string | 问诊单号 |
| `status` | string | 问诊状态枚举 |
| `riskLevel` | string | `low` / `medium` / `high` |
| `chiefComplaint` | string | 主诉 |
| `symptomSummary` | string | 症状摘要 |
| `aiAnalysis` | string | AI 分析 |
| `aiAdvice` | string | AI 就诊建议 |
| `urgency` | string | 紧急程度 |
| `symptomCategory` | string | 统一症状分类 |
| `suggestedDepartmentId` | integer | AI 建议科室 ID |
| `suggestedDepartmentName` | string | AI 建议科室名称 |
| `departmentId` | integer | 最终接诊科室 ID |
| `departmentName` | string | 最终接诊科室名称 |
| `doctorId` | integer | 接诊医生 ID |
| `doctorName` | string | 接诊医生姓名 |
| `redFlag` | boolean | 是否红旗/高风险 |
| `closeReason` | string | 关闭原因 |
| `createdAt` | string(date-time) | 创建时间 |
| `submittedAt` | string(date-time) | 提交复核时间 |
| `acceptedAt` | string(date-time) | 接诊时间 |
| `completedAt` | string(date-time) | 完成时间 |
| `disclaimer` | string | 免责声明 |

#### `ConsultationDetail`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `consultation` | `ConsultationView` | 问诊摘要 |
| `messages` | `MessageView[]` | 消息列表，按顺序号升序 |
| `symptom` | `SymptomView` | 结构化症状槽位 |
| `patientMessageCount` | integer | 患者消息数 |
| `maxRounds` | integer | 最大轮数，默认 10 |
| `canAnalyze` | boolean | 当前是否可生成分析 |
| `canSubmit` | boolean | 当前是否可提交复核 |
| `missingForSubmit` | string[] | 提交前缺失项 |

#### `MessageView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 消息 ID |
| `senderType` | string | `patient` / `ai` / `doctor` / `system` |
| `messageType` | string | `text` / `summary` / `system` |
| `content` | string | 消息内容 |
| `sequenceNo` | integer | 问诊内顺序号 |
| `createdAt` | string(date-time) | 发送时间 |

#### `SymptomView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `chiefComplaint` | string | 主诉 |
| `durationText` | string | 持续时间 |
| `severity` | string | `mild` / `moderate` / `severe` |
| `temperatureC` | number | 体温 |
| `accompanyingSymptoms` | string | 伴随症状 |
| `pastHistory` | string | 既往史 |
| `allergyHistory` | string | 过敏史 |
| `medicationHistory` | string | 用药情况 |
| `symptomCategory` | string | 症状分类 |
| `completion` | integer | 槽位完成度百分比 0-100 |

#### `AnalysisView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `summary` | string | 症状摘要 |
| `analysis` | string | 分析 |
| `advice` | string | 建议 |
| `suggestedDepartmentId` | integer | 建议科室 ID |
| `suggestedDepartmentName` | string | 建议科室名称 |
| `urgency` | string | 紧急程度 |
| `riskLevel` | string | 风险等级 |
| `symptomCategory` | string | 症状分类 |
| `careAdvice` | string[] | 居家观察建议 |
| `visitSignals` | string[] | 需就医信号 |
| `degraded` | boolean | AI 是否降级 |
| `disclaimer` | string | 免责声明 |

#### `SendMessageResponse`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `detail` | `ConsultationDetail` | 最新问诊详情 |
| `degraded` | boolean | AI 是否降级 |

#### `WorkbenchStats`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `pending` | integer | 本科室待处理数 |
| `highRiskPending` | integer | 高风险待处理数 |
| `processing` | integer | 本人处理中数 |
| `todayCompleted` | integer | 本人今日完成数 |
| `todayAccepted` | integer | 本人今日接诊数 |

#### `WorkQueueItem`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 问诊 ID |
| `consultationNo` | string | 问诊单号 |
| `patientId` | integer | 患者 ID |
| `patientName` | string | 患者显示名 |
| `patientAge` | integer | 患者年龄 |
| `patientGender` | string | 患者性别 |
| `chiefComplaint` | string | 主诉 |
| `riskLevel` | string | 风险等级 |
| `urgency` | string | 紧急程度 |
| `symptomCategory` | string | 症状分类 |
| `status` | string | 问诊状态 |
| `submittedAt` | string(date-time) | 提交时间 |
| `acceptedAt` | string(date-time) | 接诊时间 |

#### `DiagnosisView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `consultationId` | integer | 问诊 ID |
| `aiSuggestion` | string | AI 辅助建议 |
| `degraded` | boolean | AI 是否降级 |
| `similarCases` | `SimilarCaseView[]` | 相似病例 |
| `knowledge` | `KnowledgeSummary[]` | 知识检索结果 |
| `disclaimer` | string | 免责声明 |

#### `SimilarCaseView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 病例 ID |
| `caseNo` | string | 病例编号 |
| `patientAge` | integer | 病例年龄 |
| `patientGender` | string | 病例性别 |
| `chiefComplaint` | string | 主诉 |
| `keySymptoms` | string | 关键症状 |
| `diagnosis` | string | 诊断结论 |
| `similarityScore` | number | 相似度 0-100 |
| `rank` | integer | 排名 |

#### `DoctorMedicalRecordView`

> 对应 `com.chengming.med.dto.medicalrecord.MedicalRecordView`，与患者端病历视图字段不同。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 病历 ID |
| `consultationId` | integer | 问诊 ID |
| `patientId` | integer | 患者 ID |
| `doctorId` | integer | 医生 ID |
| `doctorName` | string | 医生姓名 |
| `departmentName` | string | 科室名称 |
| `chiefComplaint` | string | 主诉 |
| `presentIllness` | string | 现病史 |
| `diagnosisOpinion` | string | 诊断意见 |
| `medicalAdvice` | string | 医嘱 |
| `status` | string | `draft` / `published` |
| `publishedAt` | string(date-time) | 发布时间 |
| `version` | integer | 乐观锁版本 |
| `createdAt` | string(date-time) | 创建时间 |
| `updatedAt` | string(date-time) | 更新时间 |

#### `RecordDraft`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `chiefComplaint` | string | 主诉 |
| `presentIllness` | string | 现病史 |
| `diagnosisOpinion` | string | 诊断意见 |
| `medicalAdvice` | string | 医嘱 |
| `degraded` | boolean | AI 是否降级 |

#### `RecordHistoryView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 记录 ID |
| `changedBy` | integer | 修改人 ID |
| `changedByName` | string | 修改人名称 |
| `changeSummary` | string | 修改摘要 |
| `createdAt` | string(date-time) | 修改时间 |

#### `DoctorProfileView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `userId` | integer | 医生账号 ID |
| `username` | string | 登录账号 |
| `realName` | string | 姓名 |
| `title` | string | 职称 |
| `introduction` | string | 简介 |
| `departmentId` | integer | 科室 ID |
| `departmentName` | string | 科室名称 |
| `workStatus` | string | `online` / `offline` |
| `phone` | string | 手机号 |
| `email` | string | 邮箱 |

#### `DepartmentView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 科室 ID |
| `code` | string | 科室编码 |
| `name` | string | 科室名称 |

---

### 9.4 健康咨询与档案

#### `HealthConsultView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 咨询记录 ID |
| `type` | string | `disease` / `medication` / `report` |
| `question` | string | 问题 |
| `answer` | string | 回答 |
| `sourceType` | string | `knowledge` / `ai` / `fallback` |
| `knowledgeId` | integer | 命中的知识 ID |
| `reportId` | integer | 关联报告 ID |
| `createdAt` | string(date-time) | 创建时间 |
| `degraded` | boolean | AI 是否降级 |
| `disclaimer` | string | 免责声明 |

#### `HealthRecordView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 记录 ID |
| `metricType` | string | 指标类型 |
| `valueNumeric` | number | 主数值 |
| `valueSecondary` | number | 次数值（血压舒张压） |
| `unit` | string | 单位 |
| `measuredAt` | string(date-time) | 测量时间 |
| `abnormal` | boolean | 是否异常 |
| `note` | string | 备注 |

#### `TrendPoint`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `measuredAt` | string(date-time) | 测量时间 |
| `valueNumeric` | number | 主数值 |
| `valueSecondary` | number | 次数值 |
| `abnormal` | boolean | 是否异常 |

#### `ReportView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 报告 ID |
| `reportType` | string | 报告类型 |
| `hospital` | string | 出具医院 |
| `reportDate` | string(date) | 报告日期 |
| `interpretation` | string | 解读结果 |
| `interpretedAt` | string(date-time) | 解读时间 |
| `status` | string | `uploaded` / `interpreted` / `deleted` |
| `originalName` | string | 原始文件名 |
| `mimeType` | string | MIME 类型 |
| `fileSize` | integer | 文件大小（字节） |

#### `PatientMedicalRecordView`

> 对应 `com.chengming.med.dto.healtharchive.MedicalRecordView`，只返回已发布病历。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 病历 ID |
| `consultationId` | integer | 问诊 ID |
| `doctorName` | string | 医生姓名 |
| `departmentName` | string | 科室名称 |
| `chiefComplaint` | string | 主诉 |
| `presentIllness` | string | 现病史 |
| `diagnosisOpinion` | string | 诊断意见 |
| `medicalAdvice` | string | 医嘱 |
| `publishedAt` | string(date-time) | 发布时间 |

---

### 9.5 个人中心

#### `FavoriteView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 收藏 ID |
| `targetType` | string | 收藏对象类型 |
| `targetId` | integer | 收藏对象 ID |
| `title` | string | 标题 |
| `subtitle` | string | 副标题/摘要 |
| `status` | string | 对象状态 |
| `available` | boolean | 当前是否可用 |
| `createdAt` | string(date-time) | 收藏时间 |

#### `NotificationView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 通知 ID |
| `type` | string | `doctor_reply` / `audit_result` / `system` |
| `title` | string | 标题 |
| `content` | string | 内容 |
| `relatedType` | string | 关联对象类型 |
| `relatedId` | integer | 关联对象 ID |
| `read` | boolean | 是否已读 |
| `createdAt` | string(date-time) | 创建时间 |

#### `PersonalSummary`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `consultations` | integer | 问诊总数 |
| `healthRecords` | integer | 健康指标记录数 |
| `reports` | integer | 报告数 |
| `favorites` | integer | 收藏数 |
| `unreadNotifications` | integer | 未读通知数 |

---

### 9.6 知识

#### `KnowledgeSummary`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 知识 ID |
| `title` | string | 标题 |
| `categoryId` | integer | 分类 ID |
| `categoryName` | string | 分类名称 |
| `summary` | string | 摘要 |
| `status` | string | 知识状态 |
| `source` | string | 来源 |
| `publishedAt` | string(date-time) | 发布时间 |
| `updatedAt` | string(date-time) | 更新时间 |
| `score` | number | 全文相关度；0 表示非检索排序 |

#### `KnowledgeDetail`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 知识 ID |
| `title` | string | 标题 |
| `categoryId` | integer | 分类 ID |
| `categoryName` | string | 分类名称 |
| `summary` | string | 摘要 |
| `content` | string | 正文 |
| `keywords` | string[] | 关键词 |
| `source` | string | 来源 |
| `status` | string | 知识状态 |
| `reviewReason` | string | 驳回原因 |
| `uploadedBy` | integer | 上传人 ID |
| `uploaderName` | string | 上传人名称 |
| `reviewedBy` | integer | 审核人 ID |
| `reviewerName` | string | 审核人名称 |
| `publishedAt` | string(date-time) | 发布时间 |
| `createdAt` | string(date-time) | 创建时间 |
| `updatedAt` | string(date-time) | 更新时间 |

#### `CategoryView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 分类 ID |
| `name` | string | 分类名称 |
| `sortOrder` | integer | 排序值 |
| `status` | string | `active` / `disabled` |

---

### 9.7 看板

#### `DashboardView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `metrics` | `DashboardMetrics` | 核心指标 |
| `trends` | `DashboardTrend[]` | 每日趋势，长度等于 `rangeDays` |
| `distributions` | `DistributionItem[]` | 症状分类分布 |
| `doctorRanking` | `DoctorRankItem[]` | 医生处理排行 |
| `platformStatus` | `PlatformStatus` | 平台状态 |
| `rangeDays` | integer | 统计天数 |

#### `DashboardMetrics`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `todayConsultations` | integer | 今日问诊数 |
| `pending` | integer | 当前待处理数 |
| `completed` | integer | 累计完成数 |
| `completionRate` | number | 完成率（百分比） |
| `aiCallsToday` | integer | 今日 AI 调用数 |
| `degradedRate` | number | 降级率（百分比） |
| `avgLatencyMs` | integer | 今日平均耗时 |
| `onlineDoctors` | integer | 在线医生数 |
| `publishedKnowledge` | integer | 已发布知识数 |
| `newPatients` | integer | 范围内新增患者数 |

#### `DashboardTrend`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `date` | string(date) | 日期 |
| `consultations` | integer | 当日问诊数 |
| `aiCalls` | integer | 当日 AI 调用数 |
| `completed` | integer | 当日完成数 |

#### `DistributionItem`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `name` | string | 分类名称 |
| `value` | integer | 数量 |

#### `DoctorRankItem`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `doctorId` | integer | 医生 ID |
| `name` | string | 医生姓名 |
| `department` | string | 科室 |
| `completed` | integer | 完成数 |

#### `PlatformStatus`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `highRiskPending` | integer | 高风险待处理数 |
| `overduePending` | integer | 超时待处理数 |
| `openBadCases` | integer | 未解决坏例数 |
| `demoMode` | boolean | 演示模式 |
| `aiProvider` | string | 当前模型供应商标识 |

---

### 9.8 模型监控

#### `MonitorMetrics`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `totalCalls` | integer | 总调用数 |
| `successCalls` | integer | 成功数 |
| `failedCalls` | integer | 失败数 |
| `degradedCalls` | integer | 降级数 |
| `successRate` | number | 成功率（排除降级） |
| `failureRate` | number | 失败率（排除降级） |
| `degradedRate` | number | 降级率 |
| `avgLatencyMs` | integer | 平均耗时 |
| `todayCalls` | integer | 今日调用数 |
| `alertMessage` | string | 告警信息；未触发时省略 |

#### `CallLogView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 调用 ID |
| `scene` | string | 业务场景 |
| `taskType` | string | AI 任务类型 |
| `modelName` | string | 模型名称 |
| `startedAt` | string(date-time) | 开始时间 |
| `latencyMs` | integer | 耗时 |
| `status` | string | `success` / `failed` / `degraded` |
| `degraded` | boolean | 是否降级 |
| `totalTokens` | integer | 总 Token |
| `bizType` | string | 业务类型 |
| `bizId` | integer | 业务 ID |
| `errorMessage` | string | 错误信息 |

#### `CallLogDetail`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 调用 ID |
| `scene` | string | 业务场景 |
| `taskType` | string | AI 任务类型 |
| `modelName` | string | 模型名称 |
| `startedAt` | string(date-time) | 开始时间 |
| `finishedAt` | string(date-time) | 结束时间 |
| `latencyMs` | integer | 耗时 |
| `status` | string | 调用状态 |
| `degraded` | boolean | 是否降级 |
| `promptTokens` | integer | 输入 Token |
| `completionTokens` | integer | 输出 Token |
| `totalTokens` | integer | 总 Token |
| `bizType` | string | 业务类型 |
| `bizId` | integer | 业务 ID |
| `inputDigest` | string | 脱敏输入摘要 |
| `outputDigest` | string | 脱敏输出摘要 |
| `errorMessage` | string | 错误信息 |

#### `QualityReviewView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 评分 ID |
| `callLogId` | integer | 调用 ID |
| `scene` | string | 业务场景 |
| `taskType` | string | AI 任务类型 |
| `score` | integer | 1-5 分 |
| `comment` | string | 评语 |
| `reviewerName` | string | 评分人 |
| `reviewedAt` | string(date-time) | 评分时间 |

#### `BadCaseView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 坏例 ID |
| `callLogId` | integer | 调用 ID |
| `scene` | string | 业务场景 |
| `issue` | string | 问题描述 |
| `status` | string | `open` / `resolved` |
| `createdByName` | string | 标记人 |
| `handledByName` | string | 处理人 |
| `createdAt` | string(date-time) | 创建时间 |
| `handledAt` | string(date-time) | 处理时间 |

---

### 9.9 系统设置与审计

#### `ConfigItem`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 配置 ID |
| `group` | string | 配置分组 |
| `key` | string | 配置键 |
| `value` | string | 配置值 |
| `valueType` | string | `string` / `int` / `decimal` / `boolean` / `json` |
| `description` | string | 说明 |
| `updatedBy` | integer | 最后修改人 |
| `updatedAt` | string(date-time) | 更新时间 |

#### `RolePermissionView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 角色 ID |
| `code` | string | 角色编码 |
| `name` | string | 角色名称 |
| `permissions` | string[] | 权限编码集合 |

#### `PermissionItem`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `code` | string | 权限编码 |
| `name` | string | 权限名称 |
| `resource` | string | 资源对象 |
| `action` | string | 操作动作 |

#### `ModelConfigView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 模型配置 ID |
| `provider` | string | 供应商 |
| `modelName` | string | 模型名称 |
| `defaultModel` | boolean | 是否默认模型 |
| `timeoutMs` | integer | 超时时间 |
| `temperature` | number | 温度 |
| `maxTokens` | integer | 最大输出 Token |
| `failRateThreshold` | number | 失败率告警阈值（百分比） |
| `latencyThresholdMs` | integer | 耗时告警阈值 |
| `status` | string | `active` / `disabled` |

#### `AuditLogView`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | integer | 日志 ID |
| `actorId` | integer | 操作人 ID |
| `actorName` | string | 操作人名称快照 |
| `action` | string | 动作编码 |
| `targetType` | string | 对象类型 |
| `targetId` | integer | 对象 ID |
| `beforeSummary` | string | 变更前摘要（JSON 字符串） |
| `afterSummary` | string | 变更后摘要（JSON 字符串） |
| `resultStatus` | string | `success` / `failure` |
| `ip` | string | 操作 IP |
| `createdAt` | string(date-time) | 操作时间 |

#### `DemoDataStatus`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `seedKey` | string | 种子批次 |
| `seedVersion` | integer | 种子版本 |
| `status` | string | 种子状态 |
| `seededAt` | string(date-time) | 完成时间 |
| `detail` | string | 明细 JSON 字符串 |
| `counts` | object | 业务表数量 |
| `demoMode` | boolean | 演示模式 |

---

## 10. 未提供接口与已知限制

以下能力在 PRD 中定义，但当前后端版本尚未实现，调用方不要假设存在对应接口：

1. **知识文件上传与解析**：没有 `multipart/form-data` 上传接口，也不能解析 PDF/DOCX/TXT；当前通过 `POST /api/admin/knowledge` 以 JSON 录入正文。
2. **报告上传/下载**：只有报告列表与详情接口，没有文件上传、下载或删除接口。
3. **72 小时待处理自动关闭**：没有定时任务接口；目前只有患者撤回、禁用患者时关闭、看板超时统计。
4. **管理员释放处理中问诊**：没有释放接口（P2）。
5. **批量审核/批量下架、导出、语音输入、病历模板、引用插入**：均未实现（P1/P2）。
6. **真实大模型接入**：默认使用 `MockAiProvider`，`app.ai.provider=mock`；接入真实供应商需替换 `AiProvider` Bean。
7. **交互式 Swagger UI**：项目未引入 springdoc，本文档为静态 Markdown。
8. **前端联调**：`frontend/` 尚未建立 Vue 工程；`docs/design/ui/` 原型使用模拟数据，不调用这些接口。

---

## 11. 变更记录

| 版本 | 日期 | 变更内容 |
| --- | --- | --- |
| v1.0 | 2026-12-09 | 首次生成完整 API 文档，覆盖 20 个 Controller、87 个接口、通用约定、权限矩阵、数据模型与已知限制 |
