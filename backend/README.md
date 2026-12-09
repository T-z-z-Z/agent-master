# 澄明医疗 · 后端服务

基于 PRD 与模块计划实现的 Spring Boot 后端，采用标准分层结构：Controller、Service、Repository、DTO、Domain 分别放置，统一通过 `/api` 前缀提供接口。

## 技术栈

| 项 | 选择 |
| --- | --- |
| 运行时 | Java 23 |
| 框架 | Spring Boot 4.0.1（Spring MVC / Spring JDBC） |
| 构建 | Maven 3.9.12（已内置 `mvnw`） |
| 数据库 | MySQL 8.0+，库名 `chengming_med` |
| 认证 | 自建会话令牌 + BCrypt + 接口级权限拦截器 |
| 测试 | JUnit 6、Mockito 5、AssertJ |

## 目录结构

```
backend/
  src/main/java/com/chengming/med/
    MedApplication.java        启动入口
    controller/                REST 接口层，按资源划分
    service/                   业务规则、编排与事务边界
    repository/                JDBC 数据访问
    domain/                    行记录与领域辅助（状态机、红旗识别）
    dto/                       请求/响应对象，按业务域分子包
      auth/ user/ consultation/ knowledge/ healtharchive/ ...
    integration/ai/            模型供应商适配与演示实现
    config/                    Web、密码、模型供应商装配
    security/                  会话、权限注解与认证拦截器
    exception/                 业务异常与全局异常处理
    common/response/           统一响应与分页结构
    util/                      哈希与 JSON 工具
  src/test/java/               与服务/安全/领域类对应的单元测试
```

分层约定：Controller 只做参数接收与响应包装；Service 承担业务规则与事务，不依赖 HTTP 类型；Repository 只负责 SQL 与行映射；DTO 不包含业务逻辑。

## 初始化数据库

```bash
mysql -u root -p < ../docs/design/db/script.sql
mysql -u root -p < ../docs/design/db/init_data.sql
```

演示账号统一密码：`demo1234`。

| 账号 | 角色 | 说明 |
| --- | --- | --- |
| `patient@demo` | 患者 | 林知夏 |
| `doctor@demo` | 医生 | 周砚，呼吸内科 |
| `luqh@demo` | 医生 | 陆清和，心血管内科 |
| `admin@demo` | 超级管理员 | 陈默 |
| `content@demo` | 内容管理员 | 苏蔓 |

## 启动

推荐把本地数据库连接写在 `backend/.env`，启动时自动导入，不需要每次设置环境变量：

```bash
cd backend
cp .env.example .env
# 编辑 .env，填入 DB_USERNAME / DB_PASSWORD
./mvnw spring-boot:run
```

`.env` 已在 `.gitignore` 中，不会被提交。Spring Boot 会自动导入 `backend/.env`，同时兼容从项目根目录启动时读取；配置入口见 `src/main/resources/application.yml` 的 `spring.config.import`。

也可以继续使用环境变量覆盖：

```bash
DB_URL="jdbc:mysql://127.0.0.1:3306/chengming_med?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false" \
DB_USERNAME=root \
DB_PASSWORD=your-password \
SERVER_PORT=8080 \
./mvnw spring-boot:run
```

Windows 使用 `mvnw.cmd`。健康检查：`GET http://127.0.0.1:8080/api/health`，`database` 为 `up` 才表示连接成功。

## 测试

```bash
cd backend
./mvnw test
```

最近一次结果：105 个单元测试全部通过。测试报告见 [`docs/test/backend/BACKEND_TEST_REPORT.md`](../docs/test/backend/BACKEND_TEST_REPORT.md)。

## 接口约定

完整 API 文档见 [`docs/api/chengming-med-api.md`](../docs/api/chengming-med-api.md)，包含 87 个接口的请求参数、响应模型、权限与错误码。

- 统一响应：`{"code":0,"message":"ok","data":...}`，`code=0` 表示成功。
- 认证：`Authorization: Bearer <token>`；未登录返回 401，权限不足返回 403。
- 分页：`page` 从 1 开始，`pageSize` 有上限；返回 `items/total/page/pageSize`。
- 时间：`DATETIME(3)`，JSON 使用 ISO-8601 本地时间。
- 免责声明：AI 相关响应均返回 `disclaimer` 字段。

主要入口：

| 端 | 前缀 |
| --- | --- |
| 认证 | `/api/auth/*` |
| 患者 | `/api/patient/*` |
| 医生 | `/api/doctor/*` |
| 管理 | `/api/admin/*` |
| 知识检索（患者/医生共用） | `/api/knowledge/*` |
| 演示数据状态（公开） | `/api/demo/status` |

## 当前限制

- 模型网关支持 Mock（默认）与 DeepSeek 两种实现，通过 AI_PROVIDER 与 DEEPSEEK_API_KEY 切换；Key 只通过 backend/.env 或环境变量提供，不要提交到仓库。
- 知识库当前通过 JSON 录入正文，PDF/DOCX/TXT 上传解析尚未实现。
- 72 小时待处理自动关闭尚未接入定时任务；已有超时统计与禁用/撤回关闭能力。
- 未实现批量审核、导出、语音输入、病历模板、管理员释放处理中问诊等 P2 项。
