# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## 项目现状

- `backend/` 已完成 Spring Boot 后端脚手架与 17 个业务/基础模块的实现，采用标准分层结构（`controller` / `service` / `repository` / `dto` / `domain`），单元测试 92 个全部通过，详见 `docs/test/backend/BACKEND_TEST_REPORT.md`。
- `frontend/` 已完成 Vue 3 + Vite 前端应用，对接后端 87 个接口，覆盖患者、医生、管理员三端；联调结果见 `docs/test/frontend/FRONTEND_INTEGRATION_REPORT.md`，页面截图在 `docs/test/frontend/screenshots/`。
- `docs/design/ui/` 下已有 Vue 3 静态原型，仅用于 UI 演示，不是生产前端代码；该原型作为设计文档资产保留在 `docs/`，不迁入 `frontend/`。
- 后端已知缺口：知识文件上传解析、72 小时自动关闭定时任务、部分 P2 功能、真实模型供应商接入，详见 `backend/README.md` 与测试报告。

## 技术栈

- 前端：Vue 3.5（`<script setup>`）+ Vite 7 + Vue Router 4，使用 JavaScript；代码放在 `frontend/`，使用 npm 管理依赖。
- 后端：Spring Boot 4.0.1 + Spring MVC + Spring JDBC，Java 23，Maven 3.9.12（已内置 `mvnw`），包根 `com.chengming.med`，代码放在 `backend/`。
- 数据库：MySQL 8.0+，库名 `chengming_med`；建表与初始化脚本在 `docs/design/db/`。
- 设计原型：`docs/design/ui/` 下的 Vue 3 静态原型仅用于 UI 演示，不是生产前端代码，不要与 `frontend/` 的 Vue 应用混淆；按约定保留在 `docs/`，不移动。

## 常用命令

前端（在 `frontend/` 下执行）：

```bash
npm install        # 首次安装依赖
npm run dev        # 开发服务器，默认 http://127.0.0.1:5173
npm run build      # 生产构建，输出 dist/
npm run preview    # 预览构建产物，默认 http://127.0.0.1:4173
```

Vite 已把 `/api` 代理到 `http://127.0.0.1:8080`，开发与预览均无需额外处理跨域；可用 `VITE_API_BASE_URL` 指向其他后端地址，代理目标可用 `VITE_PROXY_TARGET` 覆盖。

后端（在 `backend/` 下执行；Windows 使用 `mvnw.cmd`）：

```bash
./mvnw test                       # 运行全部单元测试
./mvnw -Dtest=AuthServiceTest test  # 只运行单个测试类
./mvnw -Dtest=AuthServiceTest#loginSuccessCreatesSessionAndReturnsUser test  # 单个测试方法
./mvnw -DskipTests package        # 打包
./mvnw spring-boot:run            # 启动，默认 8080
```

数据库初始化（在项目根目录执行）：

```bash
mysql -u root -p < docs/design/db/script.sql
mysql -u root -p < docs/design/db/init_data.sql
```

本地连接推荐写在 `backend/.env`（复制 `backend/.env.example` 后填写），Spring Boot 启动时自动导入；`backend/.env` 已被 `.gitignore` 忽略，禁止提交真实密码。也可以用环境变量覆盖：`DB_URL`、`DB_USERNAME`、`DB_PASSWORD`、`SERVER_PORT`。演示账号统一密码 `demo1234`。测试不依赖数据库；需要集成验证时再启动本地 MySQL。

在 IDEA 中直接运行 `MedApplication` 时，工作目录需为 `backend`，这样 `./.env` 才能被导入；如果工作目录不确定，使用环境变量或 `./mvnw spring-boot:run`。

## 目录结构

- `backend/` — Spring Boot 后端服务，按标准分层组织：`controller/`（接口）、`service/`（业务）、`repository/`（数据访问）、`dto/`（按业务域分组的请求响应对象）、`domain/`（行记录与领域辅助）、`integration/ai/`（模型适配）、`config/`、`security/`、`exception/`、`common/response/`、`util/`
- `frontend/` — Vue 3 应用：`src/api/`（fetch 封装与 87 个接口方法）、`src/stores/`（会话与提示）、`src/router/`（路由、角色与权限守卫）、`src/components/`（布局与通用组件）、`src/views/{patient,doctor,admin}/`（三端页面）、`src/styles/main.css`（设计令牌）
- `docs/` — 项目文档与设计资产（PRD、模块计划、UI 原型、API 文档等）；文档索引在 `docs/README.md`，完整接口文档在 `docs/api/chengming-med-api.md`，前后端联调报告在 `docs/test/frontend/`

目录归属规则：生产前端代码、构建配置与前端依赖清单放在 `frontend/`；后端源码、构建配置与数据库相关配置放在 `backend/`；项目级文档、设计资产、接口文档与测试报告放在 `docs/`。根目录只保留 `CLAUDE.md`、`.gitignore` 等仓库级文件。模块根目录的 `README.md` 作为模块入口说明保留在原模块，不强制迁入 `docs/`。`docs/design/ui/` 的静态原型属于设计文档资产，继续留在 `docs/`。

三个目录的职责划分是固定的，新文件应放入对应目录；跨层共享的约定优先写进 `docs/`，而不是散落在代码注释里。

## 关键工作习惯（必须遵守）

### 1. 文档生成后必须复核

任何文档（包括 `docs/` 下的文档、README、设计/接口文档，以及本文件的修改）生成后，按以下顺序处理：

1. **AI 自动复核**：先自行检查事实是否准确、是否与当前代码一致、是否存在内部矛盾或遗漏、格式是否统一。发现问题直接修正。
2. **提交用户复核**：把复核后的文档交给用户审核，并明确列出本次 AI 复核发现的问题与做出的修改。
3. **等待确认**：在用户确认之前，文档视为未完成。不要宣称已完成，也不要把未经确认的文档作为定稿继续向下游使用。
4. 用户提出修改后，重复第 1–2 步。

### 2. 每次会话结束必须提交并推送

每次会话结束前，必须把本项目本次产生的全部产物（代码、文档、配置等）提交到本地 git 仓库，并 push 到远程仓库：

- 远程仓库：https://github.com/T-z-z-Z/agent-master.git
- 默认分支：`main`

```bash
git status --short        # 先确认将要提交的内容
git add -A
git commit -m "<说明本次改动的 why>"
git push origin main
```

要求：

- 提交前检查变更范围，不要把无关改动或敏感信息（密钥、`.env`、凭据）带入提交。
- 提交信息说明“为什么改”，而不是简单罗列“改了什么”。
- 如果 push 失败（无凭据、网络、权限等），必须明确告知用户失败原因，不得静默跳过或谎报成功。
