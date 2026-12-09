# 后端单元测试报告

> 测试对象：`backend/`（Spring Boot 4.0.1，Java 23）
> 测试日期：2026-12-04
> 测试类型：模块级单元测试 + 临时 MySQL 集成冒烟
> 状态：**待用户复核**（按项目约定，用户确认前不作为最终验收结论）
> 后续变更：2026-12-09 接入 DeepSeek（见 [设计文档](../../superpowers/specs/2026-12-09-deepseek-integration-design.md)），当前单元测试 105 个通过；本报告其余内容是 2026-12-04 的快照。

## 1. 测试范围与方法

- 以模块为单位，对 Service 层业务规则编写 JUnit 5 / Mockito 单元测试，覆盖认证、问诊状态机、红旗拦截、知识可见性、AI 降级、接诊并发、病历发布、统计口径、权限校验等关键规则。
- 单元测试不依赖数据库与 Spring 容器，Repository 与外部网关使用 Mockito 替身，保证测试可重复、执行快。
- 额外使用隔离的 MySQL 8.0.41 实例（端口 3307）加载 `docs/design/db/script.sql` 与 `init_data.sql`，启动后端 Jar 进行 HTTP 集成冒烟，验证真实 SQL 与 Spring 装配。
- 本次临时数据库、后端进程仅用于验证，验证结束后关闭并清理，不影响本机既有 MySQL 80 服务。

## 2. 执行方式

```bash
cd backend
./mvnw test
```

环境：

| 项 | 版本 |
| --- | --- |
| Java | 23（Oracle JDK 23） |
| Maven | 3.9.12（`mvnw`） |
| Spring Boot | 4.0.1 |
| JUnit | 6.0.1 |
| Mockito | 5.20.0 |
| 操作系统 | Windows 11 |
| 数据库（集成冒烟） | MySQL 8.0.41 |

## 3. 结果汇总

| 指标 | 数值 |
| --- | --- |
| 测试类 | 20 |
| 测试方法 | 92 |
| 通过 | 92 |
| 失败 | 0 |
| 错误 | 0 |
| 跳过 | 0 |
| 总耗时 | 约 3.6 秒（报告汇总时间） |
| 构建结果 | `BUILD SUCCESS` |

## 4. 分模块明细

| 模块 | 测试类 | 用例数 | 结果 | 重点覆盖 |
| --- | --- | ---: | --- | --- |
| 认证与权限 | `AuthServiceTest` | 8 | 通过 | 登录成功/失败、禁用账号、重复注册、密码强度、会话过期/失效、改密后会话全部失效 |
| 认证与权限 | `AuthInterceptorTest` | 5 | 通过 | 未登录 401、无效令牌 401、权限不足 403、成功写入并清理上下文、无权限注解仅校验登录 |
| 用户模块 | `PatientProfileServiceTest` | 3 | 通过 | 角色限制、手机号格式与唯一性、资料更新与审计 |
| AI 模型网关 | `AiGatewayServiceTest` | 5 | 通过 | 成功调用留痕、供应商异常降级、超时降级、空回复降级、提示词模板渲染 |
| 知识库管理 | `KnowledgeServiceTest` | 7 | 通过 | 审核通过/驳回原因、下架状态限制、检索分支、创建校验、分类删除保护、未发布不可见 |
| 智能问诊 | `ConsultationServiceTest` | 11 | 通过 | 单日上限、草稿与问候语、提交后禁止对话、红旗中断、三轮两槽位门槛、结构化分析落库、提交、撤回、医生数据范围、接诊医生查看完整对话 |
| 智能问诊 | `ConsultationStateMachineTest` | 2 | 通过 | 合法流转与终态/非法流转拒绝 |
| 智能问诊 | `RedFlagDetectorTest` | 3 | 通过 | 急症关键词、超高热、正常症状不误报 |
| 健康咨询 | `HealthConsultationServiceTest` | 4 | 通过 | 疾病问答优先知识库、用药降级、报告归属校验、类型校验 |
| 健康档案 | `HealthArchiveServiceTest` | 4 | 通过 | 血压双值校验、异常标记、趋势类型校验、患者数据范围 |
| 个人中心 | `PersonalCenterServiceTest` | 4 | 通过 | 下架内容不可收藏、待处理问诊阻止注销、注销脱敏与会话失效、密码校验 |
| 医生工作台 | `WorkbenchServiceTest` | 5 | 通过 | 角色限制、离线不可接诊、接诊成功通知、并发接诊冲突、跨科室拒绝 |
| 辅助诊断 | `DiagnosisServiceTest` | 4 | 通过 | 未接诊不可用、仅接诊医生可用、相似病例快照、既有快照复用 |
| 病历管理 | `MedicalRecordServiceTest` | 6 | 通过 | 发布完成问诊并通知、已发布不可改、版本冲突、字段校验、AI 草稿解析、他人问诊拒绝 |
| 个人设置 | `DoctorSettingsServiceTest` | 4 | 通过 | 角色限制、工作状态校验、状态更新、手机号冲突 |
| 数据看板 | `DashboardServiceTest` | 1 | 通过 | 完成率、降级率、平均耗时、30 天趋势补零、平台风险指标 |
| 用户管理 | `AdminUserServiceTest` | 6 | 通过 | 医生必须绑定科室、重复账号、禁止禁用自己、禁用患者关闭问诊、处理中医生不可禁用、重置密码 |
| 模型监控 | `ModelMonitorServiceTest` | 4 | 通过 | 成功率排除降级、失败率告警、评分范围、坏例已处理冲突、问题描述校验 |
| 系统设置 | `SystemSettingsServiceTest` | 4 | 通过 | 配置类型校验、角色基础权限保护、模型超时校验、演示模式写入 |
| 演示数据 | `DemoDataServiceTest` | 2 | 通过 | 未初始化状态、种子批次与数量返回 |
| **合计** | **20 个测试类** | **92** | **全部通过** | |

## 5. 关键规则覆盖

| 规则 | 对应测试 | 结论 |
| --- | --- | --- |
| 未登录与越权在接口层拦截 | `AuthInterceptorTest`、各 Service 角色校验 | 通过 |
| 患者只能访问本人问诊/档案/咨询 | `ConsultationServiceTest`、`HealthConsultationServiceTest`、`HealthArchiveServiceTest` | 通过 |
| 医生只能处理本科室待处理、本人接诊数据 | `WorkbenchServiceTest`、`DiagnosisServiceTest`、`MedicalRecordServiceTest` | 通过 |
| 问诊状态机与非法流转拒绝 | `ConsultationStateMachineTest`、`ConsultationServiceTest` | 通过 |
| 至少 3 轮且两项槽位才可分析 | `ConsultationServiceTest` | 通过 |
| 红旗症状不依赖模型且可豁免轮次 | `RedFlagDetectorTest`、`ConsultationServiceTest` | 通过 |
| 模型超时/失败自动降级且流程继续 | `AiGatewayServiceTest` | 通过 |
| 并发接诊只有一次成功 | `WorkbenchServiceTest` | 通过 |
| 一问诊唯一病历、发布后完成问诊 | `MedicalRecordServiceTest` | 通过 |
| 只有已发布知识可检索 | `KnowledgeServiceTest` + 集成冒烟 | 通过 |
| 统计口径：降级不计入成功率、失败率告警 | `ModelMonitorServiceTest`、`DashboardServiceTest` | 通过 |
| 角色基础权限不可被清空导致锁死 | `SystemSettingsServiceTest` | 通过 |
| 关键操作写审计日志 | 各 Service 审计调用 + 集成冒烟 | 通过 |

## 6. 集成冒烟验证

### 6.1 环境

- 隔离 MySQL 8.0.41，端口 3307，临时数据目录，验证后关闭。
- 执行 `script.sql`：35 张表、54 个外键成功创建。
- 执行 `init_data.sql`：6 科室、13 账号、30 知识、15 病例、20 问诊、10 病历、100 条模型调用。
- 后端 Jar 以 `SERVER_PORT=18080` 启动，`GET /api/health` 返回 `database=up`。

### 6.2 通过的冒烟场景（10 项）

| # | 场景 | 结果 |
| --- | --- | --- |
| 1 | 患者登录、查看资料、知识检索 | 通过 |
| 2 | 创建问诊、3 轮对话、生成分析、提交复核 | 通过 |
| 3 | 医生工作台查看待处理、接诊、辅助诊断、生成并发布病历 | 通过 |
| 4 | 患者查看已完成问诊与已发布病历 | 通过 |
| 5 | 健康指标新增与趋势、报告列表、健康咨询、个人中心汇总 | 通过 |
| 6 | 管理员看板、用户列表、知识审核、模型监控、系统配置、审计查询 | 通过 |
| 7 | 患者访问管理接口 403、未登录 401、跨科室医生不可见待处理单 | 通过 |
| 8 | 红旗症状立即提示 120、允许提交与撤回 | 通过 |
| 9 | 两名请求并发接诊同一问诊，仅一次成功，另一次 409 | 通过 |
| 10 | 知识创建→审核→可检索→下架→不可检索；医生账号创建→重置密码→禁用 | 通过 |

### 6.3 冒烟中发现并修复的问题

| 问题 | 现象 | 修复 |
| --- | --- | --- |
| Bean 循环依赖 | 启动失败：`webConfig → authService → passwordEncoder` | 将 `PasswordEncoder` 拆分到独立 `PasswordConfig` |
| 工作台 SQL 列错误 | 待处理列表 500：`Unknown column 'p.gender'` | 改为读取 `patient_profile.gender` |
| 分析资格判断错误 | 3 轮完成后 `canAnalyze=false` | 将“槽位缺失”和“未生成分析”拆成两个判断 |
| 演示科室建议偏差 | 咳嗽伴咽痛被建议到耳鼻喉科 | 模型演示实现中优先按咳嗽/发热归入呼吸内科 |

## 7. 未覆盖与已知限制

1. 知识文档上传与 PDF/DOCX/TXT 解析未实现，当前通过 JSON 录入正文；这是知识库 P0 的缺口。
2. 72 小时待处理自动关闭尚未接入定时任务；目前只有超时统计、患者撤回、禁用患者时关闭。
3. 管理员释放处理中问诊、批量审核、导出、语音输入、病历模板等 P2 项未实现。
4. 模型供应商为演示 `MockAiProvider`，未接真实大模型；网关已预留 `AiProvider` 扩展点。
5. 单元测试以 Service 层为主，未使用 `@SpringBootTest` 做容器级测试；真实 SQL 由临时 MySQL 冒烟覆盖，但未纳入自动化 CI。
6. 通知偏好、隐私设置仅实现注销与通知已读，未实现细粒度偏好。
7. 未做压力测试与并发容量验证（NFR-04 的 20 并发会话尚未实测）。

## 8. 结论

- 92 个单元测试全部通过，覆盖 17 个业务模块与 3 个共享基础模块的关键规则。
- 临时 MySQL 环境下完成建库、初始化、启动与 10 项 HTTP 冒烟，主链路与越权/降级/并发场景可复现。
- 后端已达到可演示的纵向闭环，但存在第 7 节列出的功能缺口，不能视为 PRD 全量完成。
- 本报告与后端代码待用户复核；用户确认后再进入下一阶段（如知识上传补齐、真实模型接入或前端联调）。
