# 澄明医疗 · 前端应用

基于 Vue 3 + Vite 的前端应用，对接 `backend/` 的 Spring Boot 接口，覆盖患者端、医生端和管理端三类工作区。设计语言沿用 `docs/design/ui/` 原型的深色临床工作台风格，页面数据全部来自真实后端接口，不使用前端模拟数据。

## 技术栈

| 项 | 选择 |
| --- | --- |
| 框架 | Vue 3（`<script setup>`） |
| 构建 | Vite 7 |
| 路由 | Vue Router 4（HTML5 History） |
| 状态 | 轻量响应式 store（`src/stores/`），无额外状态库 |
| 请求 | 原生 `fetch` 封装，统一响应与错误处理 |
| 样式 | 单文件组件 + `src/styles/main.css` 设计令牌 |

## 启动

后端需先启动在 `http://127.0.0.1:8080`，数据库初始化见根目录 `CLAUDE.md`。

```bash
cd frontend
npm install
npm run dev
```

打开 `http://127.0.0.1:5173`。Vite 开发服务器会把 `/api` 代理到后端，因此默认无需处理跨域。

演示账号统一密码 `demo1234`：

| 账号 | 角色 |
| --- | --- |
| `patient@demo` | 患者 · 林知夏 |
| `doctor@demo` | 医生 · 周砚（呼吸内科） |
| `luqh@demo` | 医生 · 陆清和（心血管内科） |
| `admin@demo` | 超级管理员 · 陈默 |
| `content@demo` | 内容管理员 · 苏蔓 |

构建与预览：

```bash
npm run build
npm run preview
```

预览端口 `4173`，同样配置了 `/api` 代理。

## 配置

默认 API 前缀为 `/api`，通过 `VITE_API_BASE_URL` 覆盖，示例见 `.env.example`：

```properties
VITE_API_BASE_URL=/api
```

若前端独立部署且后端已配置 CORS，可改为后端完整地址（例如 `http://127.0.0.1:8080/api`）。代理目标可通过 `VITE_PROXY_TARGET` 调整。

## 目录结构

```
frontend/
  src/
    api/
      client.js             fetch 封装：Base URL、Bearer Token、统一响应、ApiError、401 处理
      index.js              按业务域分组的接口函数（覆盖 87 个后端接口）
    stores/
      auth.js               登录会话、角色、权限判断
      toast.js              全局提示
    router/
      index.js              路由表、角色守卫、权限守卫、401 跳转
    components/
      AppShell.vue          侧边导航 + 顶栏 + 内容区
      ModalDialog.vue       模态框
      TrendChart.vue        SVG 趋势图
      StatCard / Badge / Pager / EmptyState / LoadingBlock / ToastHost / Icon
    views/
      LoginView.vue         登录（含演示账号快捷填充、后端健康检查）
      RegisterView.vue      患者注册并自动登录
      KnowledgeView.vue     知识检索（患者 / 医生共用）
      KnowledgeDetailView.vue
      patient/              患者概览、问诊会话、健康咨询、健康档案、个人中心
      doctor/               工作台、问诊处理、个人设置
      admin/                数据看板、用户管理、知识库管理、模型监控、系统设置、审计日志
    styles/main.css         设计令牌与全局组件样式
    utils/                  时间格式化、枚举字典
```

## 前后端约定

- 统一响应：`{ code, message, data }`，`code=0` 为成功；`ApiError` 保留 HTTP 状态码与服务端消息。
- 认证：登录后保存 Bearer Token（localStorage）与用户信息；每个请求自动附带 `Authorization` 头。
- 401：清除会话并跳转登录页，保留原始地址用于登录后回跳。
- 403：由页面提示服务端消息；管理员菜单按权限点自动收敛。
- 时间：后端返回 ISO-8601 本地时间，前端按本地时区展示。
- 免责声明：涉及 AI 的页面固定展示演示免责声明。

## 已覆盖的主要流程

- 患者：登录 / 注册、发起问诊、多轮对话、生成分析、提交复核、撤回、健康咨询、指标记录与趋势、报告与病历查看、收藏、通知、资料修改、修改密码、注销账号、知识检索。
- 医生：工作台统计、待处理筛选、接诊、完整对话、AI 辅助诊断与相似病例、知识检索、AI 病历草稿、保存 / 发布病历、修改历史、工作状态与个人资料。
- 管理：数据看板、用户查询 / 创建 / 启停 / 重置密码 / 调整科室、知识 CRUD 与审核上下架、分类管理、模型监控与评分 / 坏例、系统配置 / 角色权限 / 模型参数 / 演示模式、审计日志。

## 已知限制

- Token 存于 localStorage，适用于演示环境；生产环境建议改为 httpOnly Cookie 并补充刷新机制。
- 后端暂无刷新令牌与文件上传 / 下载接口，前端相应能力未实现。
- 医生没有发送聊天消息的接口，回复通过发布病历完成。
- 管理端创建医生时的科室下拉由现有医生账号推导，因为后端未提供管理员科室列表接口。
- 演示数据集中在 2026-12-04 前后，当前日期下「今日」类指标可能为 0。
- 72 小时自动关闭依赖后端定时任务，目前后端未实现，前端仅展示状态。

联调与验证结果见 [`docs/test/frontend/FRONTEND_INTEGRATION_REPORT.md`](../docs/test/frontend/FRONTEND_INTEGRATION_REPORT.md)。
