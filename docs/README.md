# 澄明医疗 · 项目文档索引

本目录集中存放项目级文档与设计资产。代码分别位于 `frontend/`（生产前端）与 `backend/`（后端服务），模块根目录的 `README.md` 作为该模块的入口说明保留在原位。

## 目录约定

| 目录 | 内容 |
| --- | --- |
| `frontend/` | 生产 Vue 3 + Vite 应用（页面、路由、API 封装） |
| `backend/` | Spring Boot 后端服务（Controller / Service / Repository / DTO / Domain） |
| `docs/` | 项目级文档、设计资产、接口文档与测试报告 |
| 根目录 | 仅保留 `CLAUDE.md` 与 `.gitignore` 等仓库级文件 |

`docs/design/ui/` 下是一套用于 UI 设计的静态 Vue 原型，属于设计文档资产，不是生产前端代码；生产应用以 `frontend/` 为准。

## 文档列表

### 需求

- [产品需求文档（PRD）](prd/PROJECT_PRD.md)

### 设计

- [总体架构与依赖计划](design/plans/总体架构与依赖-plan.md)
- 模块计划书：`design/plans/*-plan.md`（认证与权限、智能问诊、工作台、辅助诊断、病历管理、健康档案、个人中心、知识库管理、用户管理、数据看板、模型监控、系统设置、AI 模型网关、演示数据初始化等）
- [DeepSeek 模型接入设计](superpowers/specs/2026-12-09-deepseek-integration-design.md)
- [DeepSeek 模型接入实施计划](superpowers/plans/2026-12-09-deepseek-integration.md)
- [数据库设计文档](design/db/)：建表脚本 `script.sql`、初始化数据 `init_data.sql` 与设计说明
- [UI 静态原型](design/ui/index.html)：设计阶段产物，含 [截图](design/ui/screenshots/) 与 [说明](design/ui/README.md)

### 接口

- [后端 API 文档](api/chengming-med-api.md)：87 个接口的请求、响应、权限与错误码

### 测试

- [后端单元测试报告](test/backend/BACKEND_TEST_REPORT.md)
- [前后端联调报告](test/frontend/FRONTEND_INTEGRATION_REPORT.md)
- [联调截图](test/frontend/screenshots/)

## 建议阅读顺序

1. `prd/PROJECT_PRD.md`：了解角色、流程与优先级。
2. `design/plans/`：按模块查看设计边界与数据流。
3. `design/db/`：数据库表结构与演示数据。
4. `api/chengming-med-api.md`：接口契约。
5. `frontend/README.md` 与 `backend/README.md`：启动与开发说明。
6. `test/`：单元测试与联调结果。

## 文档维护规则

- 任何文档生成或修改后，先由 AI 复核事实、代码一致性与内部矛盾，再提交用户复核；用户确认前不视为定稿。
- 新建文档应放入上表对应目录，不要把项目级文档放到 `frontend/` 或 `backend/` 根目录。
- 模块专属的启动说明保留在模块 `README.md`，通用设计、接口与测试结论写入 `docs/`。
