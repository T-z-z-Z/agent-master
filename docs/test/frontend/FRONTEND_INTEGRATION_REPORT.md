# 前后端联调报告

| 项目 | 内容 |
| --- | --- |
| 文档版本 | v0.1 |
| 联调日期 | 2026-12-09 |
| 文档状态 | 待用户复核 |
| 前端 | Vue 3.5 + Vite 7 + Vue Router 4（`frontend/`） |
| 后端 | Spring Boot 4.0.1 + Spring JDBC，`http://127.0.0.1:8080` |
| 数据库 | MySQL 8.0.41，库名 `chengming_med` |
| 接口契约 | `docs/api/chengming-med-api.md`（87 个接口） |

---

## 1. 联调目标与范围

本次联调把此前只有静态原型和接口文档的项目，补齐为可运行的前端应用，并与真实后端接口打通：

1. 在 `frontend/` 建立 Vue 3 + Vite 应用，按患者 / 医生 / 管理员三类工作区组织路由。
2. 对 `docs/api/chengming-med-api.md` 中的 87 个接口做统一封装，页面不再使用模拟数据。
3. 建立登录会话、角色守卫、权限守卫、统一错误处理、加载态与空状态。
4. 用真实后端完成核心闭环：患者发起问诊 → AI 追问与分析 → 提交复核 → 医生接诊 / 辅助诊断 / 发布病历 → 患者收到通知并查看病历。
5. 通过构建、页面巡检、API 链路和 UI 交互四类检查验证联调结果。

不在本次范围：知识文件上传解析、报告文件上传下载、72 小时自动关闭等后端尚未实现的接口；真实大模型供应商接入。

---

## 2. 集成方式

### 2.1 请求链路

```
浏览器 (Vue Router)
  → 页面调用 src/api/index.js 中的业务方法
  → src/api/client.js：拼接 /api、注入 Bearer Token、解析统一响应
  → Vite 代理 /api → http://127.0.0.1:8080
  → Spring Boot Controller → Service → Repository → MySQL
```

- 开发与预览均通过 Vite 代理转发 `/api`，默认不需要处理 CORS；也支持用 `VITE_API_BASE_URL` 指向后端完整地址。
- 后端统一响应 `{ code, message, data }`，`code !== 0` 或 HTTP 非 2xx 时转换为 `ApiError`，页面统一用 Toast 呈现服务端中文提示。
- `401` 清除本地会话并跳转登录页，携带 `redirect` 参数，登录后回到原页面。
- 路由守卫在进入页面前恢复会话（`GET /auth/me`），并按角色与权限点收敛可访问路由；管理员侧边栏也按权限点过滤菜单。

### 2.2 认证与会话

- 登录成功后保存 `token`、`expiresAt` 与用户信息；后端会话默认 7 天。
- 每个请求自动附带 `Authorization: Bearer <token>`。
- 演示环境为便于刷新保持登录，Token 存在 `localStorage`。这是演示取舍，生产环境应改为 httpOnly Cookie 并增加刷新机制。
- 修改密码、注销账号后本地会话立即清除并回到登录页。

### 2.3 页面与接口映射

`src/api/index.js` 中的 87 个方法与接口文档的 87 个接口一一对应，按业务域分组：

| 分组 | 方法数 | 主要页面 |
| --- | ---: | --- |
| `systemApi` | 2 | 登录页健康检查、系统设置中的演示数据状态 |
| `authApi` | 5 | 登录、注册、当前用户、修改密码、退出 |
| `patientApi` | 28 | 患者概览、智能问诊、健康咨询、健康档案、个人中心 |
| `knowledgeApi` | 3 | 患者 / 医生知识检索与详情 |
| `doctorApi` | 14 | 工作台、问诊处理、辅助诊断、病历、医生设置 |
| `adminApi` | 35 | 看板、用户、知识库、模型监控、系统设置、审计 |

---

## 3. 功能覆盖

### 3.1 患者端

| 页面 | 路由 | 已接入能力 |
| --- | --- | --- |
| 概览 | `/patient` | 个人汇总、最近问诊、未读通知、健康资料 |
| 智能问诊 | `/patient/consultations` | 列表筛选、分页、创建问诊 |
| 问诊会话 | `/patient/consultations/:id` | 多轮对话、症状槽位、生成分析、提交复核、撤回 |
| 健康咨询 | `/patient/health-consult` | 疾病问答 / 用药指导 / 报告解读、历史记录 |
| 健康档案 | `/patient/archive` | 指标增删、趋势图、检查报告、已发布病历 |
| 知识库 | `/patient/knowledge` | 分类筛选、关键词检索、详情、收藏 |
| 个人中心 | `/patient/center` | 收藏、通知、资料、修改密码、注销账号 |

### 3.2 医生端

| 页面 | 路由 | 已接入能力 |
| --- | --- | --- |
| 工作台 | `/doctor` | 统计、待处理筛选、接诊、处理中列表 |
| 问诊处理 | `/doctor/consultations/:id` | 完整对话、症状槽位、接诊、AI 辅助诊断、相似病例、知识检索、病历草稿 / 保存 / 发布、修改历史 |
| 知识检索 | `/doctor/knowledge` | 与患者端共用知识检索与详情 |
| 个人设置 | `/doctor/settings` | 医生资料、工作状态、科室列表、修改密码 |

### 3.3 管理端

| 页面 | 路由 | 已接入能力 |
| --- | --- | --- |
| 数据看板 | `/admin` | 核心指标、7/30 天趋势、分布、医生排行、平台状态 |
| 用户管理 | `/admin/users` | 角色 / 状态 / 关键词查询、创建医生或管理员、详情、启停、重置密码、调整科室 |
| 知识库管理 | `/admin/knowledge` | 知识 CRUD、审核 / 驳回 / 下架 / 重新提交、软删除、分类管理 |
| 模型监控 | `/admin/monitor` | 调用概览、调用记录与详情、随机抽样评分、评分记录、坏例标记与解决 |
| 系统设置 | `/admin/settings` | 系统参数、角色权限、模型参数、演示模式开关与演示数据状态 |
| 审计日志 | `/admin/audit` | 操作人 / 动作 / 时间筛选、前后摘要查看 |

---

## 4. 验证结果

### 4.1 构建检查

在 `frontend/` 执行：

```bash
npm run build
```

结果：Vite 7.3.8 构建成功，70 个模块完成转换，耗时约 1 秒；产物输出到 `frontend/dist/`（已被 `.gitignore` 忽略）。无编译错误或警告级构建失败。

### 4.2 页面渲染巡检

使用 headless Chrome（CDP）以 1440×900 视口逐页加载，捕获 `Runtime.exceptionThrown`、`console.error` 与 `/api/` 下 4xx/5xx 响应：

| 序号 | 页面 | 结果 |
| ---: | --- | --- |
| 1 | `/login` | 通过 |
| 2 | `/patient` | 通过 |
| 3 | `/patient/consultations` | 通过 |
| 4 | `/patient/consultations/:id` | 通过 |
| 5 | `/patient/archive` | 通过 |
| 6 | `/patient/health-consult` | 通过 |
| 7 | `/patient/knowledge` | 通过 |
| 8 | `/patient/center` | 通过 |
| 9 | `/doctor` | 通过 |
| 10 | `/doctor/consultations/:id` | 通过 |
| 11 | `/doctor/settings` | 通过 |
| 12 | `/doctor/knowledge` | 通过 |
| 13 | `/admin` | 通过 |
| 14 | `/admin/users` | 通过 |
| 15 | `/admin/knowledge` | 通过 |
| 16 | `/admin/monitor` | 通过 |
| 17 | `/admin/settings` | 通过 |
| 18 | `/admin/audit` | 通过 |

合计 **18 个页面**，**0 个前端异常、0 个控制台错误、0 个 API 4xx/5xx**。三类演示账号均能登录并进入对应工作区。

### 4.3 核心业务 API 链路

通过脚本按前端实际请求体调用后端，完成一次完整闭环：

| 步骤 | 结果 |
| --- | --- |
| 患者创建问诊 | 问诊 #21，状态 `draft`，首条 AI 消息 1 条 |
| 连续发送 3 条症状消息 | 状态转为 `in_progress`，患者轮次 3，`canAnalyze=true`，未降级 |
| 生成症状分析 | 风险 `low`，建议科室「呼吸内科」，紧急程度「2-3 天内门诊」 |
| 提交复核 | 状态 `pending`，进入呼吸内科待处理池，`canSubmit=true`、缺失项为空 |
| 医生待处理列表 | 能看到该问诊 |
| 医生接诊 | 状态 `processing`，接诊医生「周砚」 |
| 辅助诊断 | 相似病例 5 条、知识 4 条，AI 建议 213 字，未降级 |
| 生成病历草稿 | 主诉正确回填 |
| 保存并发布病历 | 病历 #11，状态 `published`，版本 1 |
| 医生侧问诊状态 | `completed`，写入修改历史「创建并发布病历」 |
| 患者通知 | 收到「医生已接诊」「医生已完成回复」两条未读通知 |
| 患者病历列表 | 出现病历 #11，医生「周砚」 |
| 患者问诊详情 | 状态 `completed`，共 8 条消息，`canAnalyze=false`、`canSubmit=false` |

结论：问诊状态机、槽位与轮次校验、AI 降级、接诊锁定、病历乐观锁、通知与病历发布链路均与接口文档一致。

### 4.4 UI 交互验证

在真实浏览器中执行页面操作，验证「页面 → API → 页面刷新」：

| 检查项 | 结果 |
| --- | --- |
| 已完成问诊详情展示状态、医生、AI 分析、对话 | 通过 |
| 健康档案「病历」标签展示新发布病历 | 通过 |
| 个人中心「消息通知」展示接诊与完成通知 | 通过 |
| 打开「记录指标」弹窗并提交体重 55.5 kg | 弹窗关闭、列表出现新记录、Toast 提示保存成功 |
| 医生工作台展示今日完成统计 | 通过 |
| 内容管理员 `content@demo` 菜单仅显示看板 / 知识库 / 审计；直接访问 `/admin/users` 被重定向回 `/admin` | 通过 |

交互过程中同样捕获到 **0 个前端异常、0 个控制台错误、0 个 API 失败**。

### 4.5 截图

截图存放于 `docs/test/frontend/screenshots/`，共 22 张：

| 文件 | 内容 |
| --- | --- |
| `01-login.png` | 登录页（双栏 + 演示账号） |
| `02-patient-home.png` | 患者概览 |
| `03-patient-consultations.png` | 问诊列表 |
| `04-patient-consultation-detail.png` | 草稿问诊会话 |
| `05-patient-archive.png` | 健康指标 |
| `06-patient-knowledge.png` | 知识库 |
| `07-patient-center.png` | 个人中心 |
| `08-doctor-workbench.png` | 医生工作台 |
| `09-doctor-consultation-detail.png` | 待接诊问诊详情 |
| `10-admin-dashboard.png` | 管理看板 |
| `11-admin-users.png` | 用户管理 |
| `12-admin-knowledge.png` | 知识库管理 |
| `13-admin-monitor.png` | 模型监控 |
| `14-admin-settings.png` | 系统设置 |
| `15-admin-audit.png` | 审计日志 |
| `16-login-mobile.png` | 移动端登录页（390×844） |
| `17-patient-completed-detail.png` | 已完成问诊（联调链路） |
| `18-patient-archive-medical.png` | 新发布病历 |
| `19-patient-center-notifications.png` | 接诊 / 完成通知 |
| `20-patient-health-record-added.png` | UI 新增健康指标 |
| `21-doctor-workbench-after.png` | 医生工作台（完成闭环后） |
| `22-content-admin.png` | 内容管理员工作区（菜单按权限收敛） |

---

## 5. 联调中发现并修复的问题

| # | 问题 | 原因 | 处理 |
| ---: | --- | --- | --- |
| 1 | 桌面端顶栏出现汉堡菜单按钮 | `.btn { display: inline-flex }` 与 `.nav-toggle { display: none }` 同权重，后定义的 `.btn` 覆盖 | 增加 `.btn.nav-toggle` 规则，仅在 ≤960px 显示 |
| 2 | Windows 下标签页右侧出现滚动条箭头 | `.tabs` 使用 `overflow-x: auto` | 隐藏滚动条但保留横向滚动 |
| 3 | 分页组件的 `v-model:page` 与 `@update:page="load"` 可能先请求后更新页码 | 两个监听器顺序不稳定 | 改为显式 `goPage(next)`：先赋值再请求 |
| 4 | 用户管理默认状态文案「正常账号」与「正常」易混淆 | 默认值实际含义是「排除已注销」 | 改为「未注销（默认）」 |
| 5 | 内容管理员仍可在地址栏直接进入无权限页面 | 仅按角色守卫，未校验权限点 | 增加路由 `permission` 元信息与权限守卫，越权时返回工作区首页 |

---

## 6. 已知限制与风险

1. **Token 存储**：存放在 `localStorage`，存在 XSS 读取风险；演示可接受，生产应改为 httpOnly Cookie + 刷新令牌。
2. **无刷新令牌**：后端未提供刷新接口，Token 过期后只能重新登录。
3. **文件能力缺失**：后端未实现知识文件上传解析、报告上传 / 下载，前端未提供对应入口。
4. **医生回复方式**：后端没有医生发送聊天消息的接口，医生通过「保存并发布病历」完成回复；前端已在问诊页明确提示。
5. **科室数据来源**：管理员创建医生 / 调整科室时的下拉框由现有医生账号的科室去重推导，因为后端没有管理员科室列表接口。
6. **今日指标为 0**：演示数据集中在 2026-12-04 前后，在 2026-12-09 查看时，看板「今日问诊」「今日 AI 调用」等为 0，属于数据时间范围导致，不是联调故障。
7. **自动关闭未实现**：72 小时待处理自动关闭依赖后端定时任务，当前后端未提供，前端只展示超时统计。
8. **前端无单元测试**：本次以构建、页面巡检、接口链路和浏览器交互验证为主；后续可补充 Vitest / Playwright 用例。

---

## 7. 运行方式

```bash
# 1. 初始化数据库（项目根目录）
mysql -u root -p < docs/design/db/script.sql
mysql -u root -p < docs/design/db/init_data.sql

# 2. 启动后端（backend/.env 需填写本地数据库账号密码）
cd backend
./mvnw spring-boot:run

# 3. 启动前端
cd frontend
npm install
npm run dev
```

访问 `http://127.0.0.1:5173`，使用 `patient@demo` / `doctor@demo` / `admin@demo`，密码均为 `demo1234`。

---

## 8. AI 复核记录

本次文档生成后按项目习惯先做 AI 复核：

1. **接口覆盖核对**：`src/api/index.js` 实际导出 87 个方法与接口文档 87 个接口数量一致；逐组核对患者 28、医生 14、管理 35、认证 5、系统 2、知识 3。
2. **页面覆盖核对**：巡检的 18 个页面与三端功能清单逐项比对，未发现文档中声称已实现但页面未接入的模块。
3. **结果真实性核对**：构建结果、页面巡检、API 链路与 UI 交互数据均来自本次实际执行输出；截图为 headless Chrome 实际渲染。
4. **字段一致性核对**：问诊详情、工作台、病历、看板、监控、配置等响应字段按接口文档模型渲染，未使用文档外的字段。
5. **修正项**：将患者 / 管理接口数量核对为实际 28 / 35（总计 87）；将「页面巡检 17 页」更正为实际 18 页；补充了「今日指标为 0」的数据时间原因；明确管理员科室下拉的推导来源与局限；补充内容管理员权限收敛验证与第 22 张截图。

文档状态为「待用户复核」。用户确认前，不作为最终联调结论。
