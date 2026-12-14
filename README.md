# 校园大型活动报名与电子票务平台（后端）

Spring Boot 单体分层应用，覆盖需求文档 M1—M11 共 11 个模块、79 个接口：认证与用户、场地、活动、场次、票种库存、报名与电子票、订单支付、现场核验、站内通知、统计工作台、AI 智能体。

接口基线见 [docs/api/openapi.json](docs/api/openapi.json) 与 [docs/api/postman_collection.json](docs/api/postman_collection.json)，需求基线见仓库根目录《校园大型活动报名与电子票务平台-需求文档.docx》。

## 1. 运行环境

| 项目 | 版本要求 | 本机已验证 |
| --- | --- | --- |
| JDK | 21 | Zulu 21.0.13 |
| Maven | 由 `mvnw` 自带，无需单独安装 | 3.10.3 |
| MySQL | 8.0 及以上 | 8.x（`localhost:3306`） |
| 操作系统 | Windows / Linux / macOS | Windows |

## 2. 环境变量

应用启动时从进程环境读取，未设置的项使用 `application.yaml` 中的默认值。

| 变量 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `DB_USER` | 否 | `root` | 数据库用户名 |
| `DB_PASSWORD` | 是 | 空 | 数据库密码。为空时启动报 `Access denied for user 'root'@'localhost' (using password: NO)` |
| `JWT_SECRET` | 否 | 内置开发密钥 | 生产环境必须换成 32 字节以上的随机串 |
| `DEEPSEEK_API_KEY` | 否 | `sk-not-configured` | 未配置时应用照常启动，`/api/agent/*` 返回 `80001`，其余模块不受影响 |
| `UPLOAD_DIR` | 否 | `./data/upload` | 图片落盘目录，首次上传时自动创建 |

`DB_PASSWORD`、`DEEPSEEK_API_KEY` 已配置为 Windows 用户级环境变量。**环境变量只在新建进程时读取**：设置后必须重开终端和 IDE，否则当前窗口里的 `mvnw` 仍然读不到。

在 PowerShell 中确认当前终端是否已注入：

```powershell
$env:DB_PASSWORD -ne $null
[Environment]::GetEnvironmentVariable('DB_PASSWORD', 'User') -ne $null
```

第二条为 `True` 但第一条为 `False`，说明变量已存进系统、只是当前终端进程太旧，重开终端即可。

## 3. 初始化数据库

只需建库，表和演示数据由应用启动时自动执行：

```sql
CREATE DATABASE IF NOT EXISTS campus_event
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_general_ci;
```

- 建表脚本 [schema.sql](src/main/resources/sql/schema.sql)：13 张表，全部 `CREATE TABLE IF NOT EXISTS`，可反复执行。
- 演示数据 [seed.sql](src/main/resources/sql/seed.sql)：4 个角色账号、3 个场地、5 个活动及场次票种、1 条广播，全部 `INSERT IGNORE` + 固定主键，重复启动不会重复插入，也不覆盖演示中新增的报名与订单。

## 4. 启动

在项目根目录执行：

```powershell
.\mvnw.cmd spring-boot:run
```

启动成功的标志：

```text
Started EventApplication in 6.857 seconds
Tomcat started on port 8080 (http)
```

打包运行：

```powershell
.\mvnw.cmd -DskipTests package
java -jar target\event-0.0.1-SNAPSHOT.jar
```

## 5. 演示账号

密码统一为 `123456`。

| 账号 | 角色 | 用途 |
| --- | --- | --- |
| `admin` | ADMIN | 用户管理、广播通知、平台概览、审计日志 |
| `organizer` | ORGANIZER | 创建活动、场次、票种，组织者工作台，导出报名与核验数据 |
| `checker` | CHECKER | 扫码核验、手动补签、核验记录 |
| `student` | PARTICIPANT | 浏览活动、报名、票夹与电子票、订单支付、智能体对话 |

## 6. 启动自测

```powershell
# 1. 登录（预期 code=0，返回 token 与 role）
$body = @{ username = 'student'; password = '123456' } | ConvertTo-Json
$login = Invoke-RestMethod http://localhost:8080/api/auth/login -Method Post `
  -ContentType 'application/json' -Body $body
$login.code; $login.data.user.role

# 2. 带令牌访问本人报名（预期 code=0）
$h = @{ Authorization = "Bearer $($login.data.token)" }
(Invoke-RestMethod 'http://localhost:8080/api/registrations/my?page=1&size=5' -Headers $h).code
```

已核验的结果（2026-12-14）：

| 检查项 | 预期 | 实测 |
| --- | --- | --- |
| `admin` / `organizer` / `checker` / `student` 登录 | `code=0`，role 正确 | 通过 |
| `GET /api/events?page=1&size=5` 游客访问 | `code=0` | 通过 |
| `GET /api/registrations/my` 不带令牌 | HTTP 401 | 通过 |
| participant 访问 `GET /api/organizer/overview` | HTTP 403 | 通过 |
| `GET /api/agent/tools` | `code=0`，6 个工具 | 通过 |
| `GET /v3/api-docs`、`/swagger-ui/index.html` | HTTP 200 | 通过 |

## 7. 接口文档与联调

| 资源 | 地址 |
| --- | --- |
| Swagger UI | http://localhost:8080/swagger-ui/index.html |
| OpenAPI JSON | http://localhost:8080/v3/api-docs |
| 静态快照 | [docs/api/openapi.json](docs/api/openapi.json) |
| Postman 集合 | [docs/api/postman_collection.json](docs/api/postman_collection.json) |

Postman 导入集合后，在集合变量中设置：

- `baseUrl` = `http://localhost:8080`
- `token` = 登录接口返回的 `data.token`（请求头 `Authorization: Bearer {{token}}`）

联调约定：

- 响应统一为 `code / message / data`，业务失败返回 HTTP 200 + 非 0 `code`；只有 401、403、404、405、500 使用非 200 状态码。
- 报名、下单、支付回调必须带 `Idempotency-Key` 请求头（UUID），重试复用同一个值；服务端以唯一索引兜底，冲突时返回首次结果。
- 分页参数 `page` 从 1 开始，`size` 默认 10、上限 100，`sort` 只接受白名单字段。
- 金额单位为元，保留两位小数；时间格式 `yyyy-MM-dd HH:mm:ss`，时区 `Asia/Shanghai`。

## 8. 常见问题

**启动报 `Access denied for user 'root'@'localhost' (using password: NO)`**

`DB_PASSWORD` 没有进入当前进程。重开终端后重试；仍失败则确认变量名拼写与 MySQL 账号密码是否一致。

**启动报 `Unknown database 'campus_event'`**

先执行第 3 节的建库语句。

**端口 8080 被占用**

```powershell
Get-NetTCPConnection -LocalPort 8080 -State Listen |
  ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }
```

或用 `java -jar target\event-0.0.1-SNAPSHOT.jar --server.port=8081` 换端口。

**`/api/agent/chat` 返回 `80001`**

未配置 `DEEPSEEK_API_KEY`，或密钥为占位值。配置后重开终端；业务模块与 `GET /api/agent/tools` 不依赖该密钥。

**上传图片后访问 `/static/...` 404**

检查 `UPLOAD_DIR` 指向的目录是否存在写权限；返回的 URL 由 `app.upload.url-prefix` 拼接，两处配置需一致。
