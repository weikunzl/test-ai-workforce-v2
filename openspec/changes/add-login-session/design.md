# design：add-login-session

> 本文只写实现取舍。需求口径见同目录 `proposal.md`、`specs/*/spec.md`、`g1-review.md`，此处不复述。
> 文中标注「S3 探针」的结论来自 S3 在工作区内用临时代码做的可行性验证（2026-12-10，日志见卡片附件 `evidence/probe*.log`），不是实现结果，S4 必须在真实分支上重测。

## Context

**落点仓库**：`test-ai-workforce`（后端 Spring Boot 单模块 + 前端 Vite/React 的 monorepo）。

**基线现状（已核实）**

| 项 | 现状 | 对本 change 的影响 |
| --- | --- | --- |
| 分支 | `main`@`9624d3f` 只有文档；`origin/feat/ai4se-demo-baseline`@`5d2b5a2` 才有 `openspec/`、CI 工作流和新版 AGENTS.md；两者自分叉点 `3028e01` 起无共同提交 | 基线取 `feat/ai4se-demo-baseline`，不是 `main` |
| S1/S2 产物 | 不在仓库任何分支里（仓库的 `openspec/changes/` 只有 `.gitkeep`） | S4 需先把 proposal / specs / g1-review 落进 change 目录 |
| 后端 | Spring Boot 2.3.3.RELEASE、Spring Cloud Greenwich、Java target 12、Lombok 1.18.18、Liquibase 3.10.3、Gradle wrapper 6.8；除 `App`、`ControllerAdvice`、`ErrorCode`、`ErrorResult`、`SwaggerConfig`、`SpringApplicationContext` 6 个文件外全是拍卖示例 | 认证能力从零搭；示例占 90% 以上代码 |
| 迁移 | `v0_init.sql` 建 `odb` 模式与表空间，另有 4 个拍卖建表脚本；只在测试配置里挂了 Liquibase，主配置没有 `spring.liquibase` 段 | 新表没有现成的上线通道 |
| 前端 | Vite 6 + React 19 + react-router 7 + axios，FSD 分层，单路由 `/`，`shared/api/http.ts` 无拦截器，无测试依赖 | 登录页、守卫、测试基线都要新建 |
| 工具链 | CI 用 Java 17；本机最高 JDK 17 | 见 D-4：基线在 JDK 17 上不能编译 |
| 仓库连接 | 卡片 `development_context` 为空，没有 `repository_id`；S4 曾回报推送凭据未就绪 | S4 动手前要先解决 |

**S3 探针得出的三个事实（S4 需在真实分支复测）**

1. JDK 17 + 未改动的基线：`compileJava` 失败，Lombok 1.18.18 报 `IllegalAccessError`（`evidence/probe1-jdk17-gradle68-unmodified.log`）。
2. JDK 17 + Gradle 6.8：`build.gradle` 原样时构建脚本能编译，但**改任意一行**（只改 Lombok 版本或只加一个依赖）就报 `Unsupported class file major version 61`（`evidence/probe2a-*.log`、`evidence/probe2b-*.log`）。也就是说 CI 会在第一次改 `build.gradle` 时失败，这不是「加安全依赖」引起的。
3. JDK 17 + Gradle 7.6.4 + Lombok 1.18.30：剥离示例并加上 `spring-boot-starter-security` 后，主代码与功能测试源集可编译，应用上下文能启动（Liquibase 在 H2 上建表、安全链生效），登录 / `me` / 初始化管理员的 Cookie 与响应体形状符合本设计（`evidence/probe3-*.log`、`evidence/probe4-*.log`、`evidence/probe4-test-output.txt`）。探针最后一个断言（空闲 30 分钟）失败，原因是探针代码没写这条规则，属探针遗漏，不构成对设计的反证。

探针还带出四个实现时必须处理的坑，已分别落到决策里：测试配置完全遮蔽主配置（D-3、D-11）；`SwaggerConfig` 在非 Web 上下文里启动失败（D-9）；CLI 方式的入口需要显式激活测试 profile（D-9）；`TruncateDatabaseService` 会清空库里全部表（D-13）。

**探针没有覆盖、本设计只能按推断落笔的部分**（风险表逐条列出）：`./gradlew clean build` 在 7.6.4 上没有跑过；用主配置（MySQL + Spring Cloud Config）真实启动没有验证；MySQL 上的 Liquibase 行为、前端测试依赖组合、真实浏览器行为都没有验证。

## Goals / Non-Goals

**Goals**

- 给 F1「登录与会话（含存活检查）」四个能力的 20 条需求、38 个场景各指定一个验证层级，做到每个场景有测试承担。
- 给出 S4 可直接执行的基线修复清单（最小改动）和一条明确的「遇到什么情况必须停下」的界线。
- 把接口契约、错误码、表结构、会话规则写成无歧义的形式，前端与后端可以据此并行开发。
- 明确拍卖示例的去向，让「登录后也用不了」可被机器验证。

**Non-Goals**

- 不重写卡片正文的 8 条验收条目，验收口径以 `g1-review.md` 的 6 条为准。
- 不升级 Spring Boot / Spring Cloud，不改 Java target，不引入新的中间件（Redis、配置项、环境变量、功能开关）。
- 不做用户的增删改、职责、公司，不找回密码，不改密码，不做登录限流和操作审计。
- 不清理已部署数据库里的拍卖表，不改部署拓扑和流水线发布流程。
- 不解决邮箱唯一场景的端到端验证（没有建用户的入口，延后到用户管理卡）。

## Decisions

### D-1 基线分支与落位

- 从 `origin/feat/ai4se-demo-baseline`@`5d2b5a2` 拉功能分支 `feat/add-login-session`（命名沿用基线分支上 AGENTS.md 的 `feat/<描述>`）。
- S4 先把 S1 的 `proposal.md`、S2 的 `specs/` 与 `g1-review.md`、S3 的 `design.md` 与 `tasks.md` 原样放进 `openspec/changes/add-login-session/`，再动代码。

**为什么**：`main` 与基线分支已经分叉，只有基线分支带 CI 和新版 AGENTS.md，CI 的 `./gradlew clean build` 只存在于这条线。S1/S2 的产物目前只在看板附件里，不进仓库就无法和代码一起归档。本卡只有这一个 change，所以不写 change_manifest。

### D-2 拍卖示例：从工作树删除，用 git 历史归档

**删除清单**

| 位置 | 内容 |
| --- | --- |
| `backend/src/main/java/com/tw/auction/{controller,usecase,infrastructure}/` | 42 个示例文件 |
| `backend/src/main/java/com/tw/auction/configration/exception/AuctionExpiredException.java` | 及 `ControllerAdvice` 中对应的一个 handler |
| `backend/src/main/generated/` | 2 个 MapStruct 实现类（路径被 gitignore 但文件被跟踪） |
| `backend/src/main/resources/db/migration/` | `v0_init.sql` 与 4 个拍卖建表脚本 |
| `backend/src/test/java/com/tw/auction/**`、`backend/src/functional-test/java/com/tw/auction/**` | 14 个测试类 + 3 个功能测试类（含 `ApiTestBase`、`TruncateDatabaseService`） |
| `backend/src/test/resources/master-test.xml` | 测试专用 changelog |

包名 `com.tw.auction` 和工程名不改（改名会波及全部文件，超出本卡）。

**归档方式**：不建归档分支、不打标签。删除前的完整代码留在 `5d2b5a2`（以及 `main`）的历史里，`git show 5d2b5a2:<路径>` 可取回。

**为什么**：留着代码但加开关，等于继续维护一套带漏洞面的死代码，还违反「不加功能开关」；归档分支需要额外的远端推送和保护规则，本卡拿不到。历史足以满足「以后想看」。

**验收的可机检形式**（对应 `auction-demo` 的 2 个场景）：删除前先从 5 个控制器里抄出全部原拍卖接口路径（至少 `/auction-commissions`、`/auction-commissions/{id}`、`/auction-commissions/{id}/proposals`、`/auction-invitations`、`/auction-invitations/{invitationId}/biding`、`/auction-invitations/{invitationId}/biding-requests`、`/auction-invitations/{invitationId}/biding-requests/{bidingRequisitionId}`、`/auction-results`），逐条断言：未登录 → 401，已登录 → 404（Boot 默认错误体）。

### D-3 `v0_init.sql` 与迁移基线

- `v0_init.sql` 随示例一起删。它只做一件事：为拍卖表建 `odb` 模式和 `cdb` 表空间，测试配置里 `odb.databasechangelog` 的记录表也依赖它。
- 新建唯一的 changelog `backend/src/main/resources/db/changelog/master.xml`（`<includeAll path="db/migration"/>`），主配置和测试配置指向同一个文件。
- **测试配置必须显式写 `spring.liquibase.change-log`**。`src/test/resources/application.yml` 会完全遮蔽主配置的同名文件（S3 探针：删掉测试里的 Liquibase 段后，虽然主配置已有 changelog，启动仍按默认路径找 `db/changelog/master.yaml` 并报文件不存在）。
- SQL 脚本用 Liquibase formatted sql，文件名保持 `V<yyyy>_<MM>_<dd>_<HH>_<mm>__<描述>.sql`，这是 `includeAll` 识别 SQL 变更集的命名约定（探针里 `V2026_12_10_01__create_auth_tables.sql` 被正确识别）。

**为什么**：没有剩下的东西需要 `odb` / `cdb`，留着它只会多出一个只为示例服务的脚本。探针没有单独验证 `v0_init.sql` 在 H2 上能否通过，所以也不把它当作可用基线的一部分。

### D-4 工具链：JDK 17 为唯一目标，只做三处最小修复

| 改动 | 位置 | 依据 |
| --- | --- | --- |
| Gradle wrapper 6.8 → 7.6.4 | `backend/gradle/wrapper/gradle-wrapper.properties` 的 `distributionUrl` | 探针 2、3：6.8 的构建脚本在 JDK 17 上改一行就崩；7.6.4 可编译 |
| Lombok 1.18.18 → 1.18.30 | `backend/build.gradle` 的 `lombokVersion` | 探针 1、4 |
| 加 `spring-boot-starter-security` | `backend/build.gradle` | D-5 |

**不动的**：Spring Boot 2.3.3.RELEASE、Spring Cloud Greenwich、`sourceCompatibility 12`、`jcenter()` 声明、CI 工作流的 Java 版本。

**为什么**：CI 已经用 Java 17，环境里最高的 JDK 也是 17，降 JDK 让 CI 通过没有出路；升 Boot 牵动 Spring Cloud、配置服务器客户端和全部 starters，风险与 F1 无关。7.6.4 是能跑在 JDK 17 上、离 6.8 最近的大版本，构建脚本改动的语义变化最小（探针里原有的 `check.dependsOn functionalTest`、自定义源集写法只产生弃用警告）。Lombok 1.18.30 是支持 JDK 17 的版本，不引入新 API。

**约束（写给 S4）**：基线修复只允许碰上表三个文件加 D-3 的两个配置文件。若在 JDK 17 上遇到这些文件内解决不了的失败，停下并回报人工，不自行降 JDK 或升 Boot。

### D-5 认证架构：Spring Security 过滤链 + 自写 Cookie 会话过滤器

- 引入 Boot 2.3.3 管理的 Spring Security 5.3.x，用 `WebSecurityConfigurerAdapter` + `@EnableWebSecurity` 配置。
- 自写 `SessionCookieFilter`，挂在 `UsernamePasswordAuthenticationFilter` 之前：读 Cookie → 校验会话 → 放入 `PreAuthenticatedAuthenticationToken(accountId, null, [])`。
- `SessionCreationPolicy.STATELESS`：不创建、不使用 `HttpSession`。
- 授权规则：`POST /api/auth/login`、`POST /api/auth/logout`、`GET /api/health/liveness` 精确匹配放行，其余 `anyRequest().authenticated()`。默认拒绝，所以 swagger、actuator 之类的路径以及今后新增的接口自动受保护。
- 未认证访问受保护路径：`AuthenticationEntryPoint` 返回 401 JSON（见 D-6），不发 `WWW-Authenticate`（会触发浏览器原生弹窗）。
- 显式关闭 `httpBasic` 和 `formLogin`（不调用即不启用）。
- 提供一个 `UserDetailsService` bean。它不参与登录流程（登录走 D-7 的服务），作用是让 Boot 的默认用户自动配置退避，否则启动时会生成一个随机密码并打进日志，违背「不预置密码」。
- 注册 `Clock` bean，所有「现在几点」都从它取（测试里用 `@Primary` 的 `MutableClock` 替换，探针已验证此法在功能测试源集里可用）。

**为什么不用别的**

| 备选 | 否决原因 |
| --- | --- |
| Shiro 或纯手写 Servlet Filter | 与 Spring 的方法级安全、测试支持脱节；后面的职责权限卡要在这上面接授权 |
| Spring Session + Redis | 需要新中间件，违反不加中间件；会话量撑不起这个成本 |
| 无状态 JWT 放 Cookie | 主动登出、空闲失效、停用账号都无法即时生效 |

### D-6 接口契约与错误码

| 接口 | 是否要求登录 | 请求 | 成功 | 失败 |
| --- | --- | --- | --- | --- |
| `POST /api/auth/login` | 否 | JSON `{email, password, keepLogin}` | 200 `{id, email, displayName}` + `Set-Cookie` | 401 `invalid_credentials`；400 `invalid_parameter` |
| `POST /api/auth/logout` | 否 | 无 | 204 + 清除 Cookie | 无 |
| `GET /api/auth/me` | 是 | 无 | 200 `{id, email, displayName}` | 401 `unauthenticated` |
| `GET /api/health/liveness` | 否 | 无 | 200 `{"status":"UP"}` | 无 |

- 响应体沿用现有的 `ErrorResult{error_code, message}`。
- `ErrorCode` 新增两个值：`UNAUTHENTICATED("unauthenticated")`、`INVALID_CREDENTIALS("invalid_credentials")`；参数错误复用现有的 `INVALID_PARAMETER("invalid_parameter")`。
- 前端靠 `error_code` 区分「需要先登录」和「凭据错误」，不靠页面判断。`invalid_credentials` 只会出现在登录接口上。

**登录的边界语义**

| 情况 | 处理 | 理由 |
| --- | --- | --- |
| 邮箱不存在、密码错误、账号已停用 | 同一状态码、同一响应体 | 三者不可区分是规格的硬要求 |
| 邮箱不存在 | 仍对一个固定的哑 BCrypt 哈希做一次校验 | 避免用响应时间判断邮箱是否存在 |
| 输入 `abc` 这类不符合组成规则的密码 | 按凭据失败处理，不做规则提示 | 登录阶段套用规则会泄露信息 |
| 缺字段、空白字段、非 JSON、超长输入 | 400 `invalid_parameter`，字段级固定文案 | 结构问题与凭据问题分开；超长输入不进入哈希计算 |
| 请求里已带有效会话再登录 | 吊销旧会话，发新 Cookie | 不留并存的会话 |
| 登出 | 无论有没有会话都返回 204 | 幂等，前端不必分支 |

**错误处理的两处改动（`ControllerAdvice`）**

1. 新增请求解析与校验异常 → 400 的 handler（JSON 不可读、参数缺失、校验失败）。**响应和日志都不回显被拒绝的值，也不带异常原文**：解析异常的信息里可能带着请求体片段，登录接口的请求体就是密码。
2. 现有的 `Throwable` 兜底从「返回 `e.getMessage()`」改为固定文案，同时以 ERROR 级别记录堆栈。异常信息可能带 SQL 片段或内部状态，不该出现在响应里。

现有 `EntityNotFoundException` → 404 的 handler 保留。

### D-7 表结构、密码与令牌

**表**（一个 changeset 建三张，带 `--rollback`）

| 表 | 列 | 约束 / 索引 |
| --- | --- | --- |
| `user_account` | `id` VARCHAR(32)、`email` VARCHAR(254)、`display_name` VARCHAR(100)、`password_hash` VARCHAR(100)、`enabled` BOOLEAN、`is_system_admin` BOOLEAN、`created_at` TIMESTAMP | 主键 `id`；`email` 唯一 |
| `login_session` | `id` VARCHAR(64)、`account_id` VARCHAR(32)、`keep_login` BOOLEAN、`created_at`、`last_seen_at`、`expires_at` TIMESTAMP | 主键 `id`；索引 `account_id`、`expires_at` |
| `admin_init_lock` | `id` INT | 主键 `id`；迁移时插入一行 `id = 1` |

所有列 `NOT NULL`。不建外键。类型只用 H2（MODE=Oracle）和 MySQL 都认的 `VARCHAR` / `BOOLEAN` / `TIMESTAMP`，探针 4 已在 H2 上验证这组 DDL 可执行。

**取舍**

| 点 | 选择 | 理由 |
| --- | --- | --- |
| 主键 | 应用生成的 32 位十六进制 UUID 字符串 | 避开 H2 Oracle 模式与 MySQL 的自增差异 |
| 邮箱存储 | 去首尾空格、转小写后入库，唯一索引建在规范化后的值上 | 唯一性不能依赖每个写入方都记得规范化；所有写入经同一个 `EmailNormalizer` |
| 密码哈希 | BCrypt，强度 10，直接用 `BCryptPasswordEncoder`（输出 60 字符，无 `{bcrypt}` 前缀） | `spring-security-crypto` 自带，不需额外依赖或配置；列宽留到 100，将来换算法不用改表 |
| 会话标识 | Cookie 里是 32 字节 `SecureRandom` 的 base64url（43 字符）；库里主键存它的 SHA-256 十六进制 | 数据库导出、备份、慢查询日志里拿不到能直接用的凭据 |
| `is_system_admin` | 本卡只存这个标志 | 它和将来职责字段的映射由职责卡决定，本卡不预设 |
| 会话校验 | 只看会话表，不读 `enabled` | 「停用不改变已有登录」的直接实现 |

**有效期**（全部用 `Clock` 计算，封装成无依赖的 `SessionExpiryPolicy`）

```
有效 ⇔ now < expires_at 且 ( keep_login 或 now − last_seen_at < 30 分钟 )
expires_at = 登录时刻 + (keep_login ? 30 天 : 12 小时)
```

- `last_seen_at` 的刷新：仅当 `now − last_seen_at > 60 秒` 才写库。写入频率有上限，且存下来的值只会落后于真实时间，空闲时限只会提前、不会延后。
- 过期会话被再次出示：当场删行，按未登录处理。另有每小时一次的定时清理，删除 `expires_at < now` 的行；按时间条件删除，多实例并发执行也无害。

### D-8 Cookie 属性

| 属性 | 取值 | 理由 |
| --- | --- | --- |
| 名称 | `AUTH_SESSION` | 与容器自带的 `JSESSIONID` 区分 |
| `Path` | `/` | 覆盖全部 `/api` |
| `Domain` | 不设 | 只发给当前主机 |
| `HttpOnly` | 是 | 脚本不可读 |
| `SameSite` | `Strict` | 跨站请求不带 Cookie；这是 D-5 关闭 CSRF 的依据之一 |
| `Secure` | 当请求是安全连接时加 | 本地与 sit 可能没有 TLS，写死会让 Cookie 发不出去 |
| 保持登录 | `Max-Age=2592000` | 30 天 |
| 未保持登录 | 不带 `Max-Age` / `Expires`（会话 Cookie），服务端 12 小时兜底 | 关闭浏览器即失效由浏览器保证 |

浏览器「恢复上次会话」可能把会话 Cookie 一并恢复，这是会话 Cookie 的固有行为，由 12 小时上限约束，不另做处理。

### D-9 首个系统管理员：命令行初始化

- 入口：`java -jar <制品>.jar init-admin`。`App.main` 判断第一个参数，不是 `init-admin` 就走原来的 Web 启动，行为不变。
- 该模式用非 Web 上下文（`WebApplicationType.NONE`）启动，只装配 CLI 需要的 bean。
- 输入：从标准输入读 4 行，依次是姓名、邮箱、密码、确认密码。有终端时用 `Console.readPassword`，不回显。
- 输出：成功打印一行「已创建系统管理员 <邮箱>」；拒绝时打印原因。两种情况都不输出密码。
- 退出码：0 成功；2 拒绝。拒绝原因：已有启用的系统管理员、邮箱已被使用、密码不符合规则、两次密码不一致、输入不完整。
- 密码不通过启动参数、环境变量或文件传递。

**并发与重复执行**：在一个事务里 `SELECT id FROM admin_init_lock WHERE id = 1 FOR UPDATE`，再检查「不存在启用的系统管理员」，再插入。两个实例同时执行时只有一个能成功；这是 `admin_init_lock` 这张单行表存在的唯一理由。探针 4 已验证 H2 接受这条加锁查询。

**随附的一处修改**：`SwaggerConfig` 加 `@ConditionalOnWebApplication(type = SERVLET)`。探针里非 Web 上下文因 `InMemorySwaggerResourcesProvider` 缺失而启动失败，加条件后通过。

**为什么不用别的**

| 备选 | 否决原因 |
| --- | --- |
| 未登录的 HTTP 初始化接口 | 一个能造管理员的匿名接口，初始化完成后也还得防着它被再次调用 |
| 启动参数或环境变量传密码 | 参数在进程列表里可见；环境变量会进诊断信息；AGENTS.md 也不允许新增环境变量 |
| 应用启动时自动建管理员 | 密码只能来自配置，等于预置密码 |

### D-10 存活检查

自写 `LivenessController`，固定返回 `{"status":"UP"}`。不碰数据库，不写任何记录，响应里没有任何环境信息。

**为什么不用 Actuator**：Actuator 的健康检查默认会访问数据库等依赖，要额外配置才能排除；响应结构带细节字段；还会一并开放一批管理端点。一个三行的控制器没有这些问题。

**「服务停止时得不到存活」**：应用不运行时没有进程能应答，这是部署层面的性质，由端到端任务里「停掉后端后 `curl` 失败」来确认，不写进自动化测试。

### D-11 主配置启用 Liquibase

- 主 `application.yml` 增加 `spring.liquibase.change-log: classpath:db/changelog/master.xml`。
- Web 启动和 `init-admin` 启动都会执行迁移，靠 Liquibase 的记录表保证只执行一次。

**为什么**：同一制品要跑 dev、sit、uat，没有单独的数据库变更流程，启动时迁移是现有依赖（`liquibase-core` 已在类路径）就能做到的方式。已部署库里原有的拍卖表不动。

### D-12 前端结构

| 位置 | 放什么 |
| --- | --- |
| `shared/api/http` | 导出「收到未认证响应时通知订阅者」的注册函数。它只认识 `error_code === 'unauthenticated'`，不知道登录页存在 |
| `features/auth` | `api`（login / logout / me 三个调用）、`model`（当前用户状态，React Context）、`ui`（登录表单） |
| `pages/login` | 登录页：邮箱、密码、保持登录复选框、登录按钮 |
| `pages/home` | 由脚手架首页改成登录后的壳：标题、当前登录人姓名、登出入口 |
| `app` | 路由、`RequireAuth` 守卫、认证状态 Provider |

- **分层约束**：`shared` 不能引用上层，所以 401 的通知机制放在 `shared`，由 `features/auth` 在 Provider 挂载时订阅。axios 拦截器只识别 `unauthenticated`；`invalid_credentials` 原样抛给登录页处理。
- **守卫**：状态未知时调一次 `me`；200 渲染子页面；401 跳 `/login`。跳转时带 `state.from`（站内路径）和 `state.reason`；`reason = 'expired'` 只在「之前已登录、之后才收到 401」时设置，登录页据此提示「登录已失效，请重新登录」。`from` 只接受以单个 `/` 开头的站内路径，否则回 `/`。
- **登录页行为**：空提交不发请求，就地提示；失败后清空密码、保留邮箱、显示服务端返回的文案；提交中禁用按钮；没有找回密码入口。
- **凭据**：不往 `localStorage` / `sessionStorage` 写任何东西，保持登录只是发给服务端的一个布尔值。

**测试工具**：Vitest + React Testing Library + jest-dom + jsdom + MSW（组件测试，在网络层拦截）；Playwright（端到端，真浏览器）。CI 工作流在 `pnpm install` 与 `pnpm build` 之间加一步 `pnpm test`。后端测试已经包含在 `./gradlew clean build` 里，不用改。Playwright 需要浏览器二进制和同时运行的前后端，不进 CI，由 S4 本地跑并留档。

### D-13 测试分层与时间控制

| 层 | 位置 | 验证什么 | 时间怎么控 |
| --- | --- | --- | --- |
| L1 单元 | `src/test`，不起 Spring | 密码规则、邮箱规范化、有效期计算、Cookie 属性、CLI 输入解析 | 直接传入时刻 |
| L2 持久化 | `src/test`，Spring + H2 | 唯一约束、按摘要查会话、初始化的加锁与检查 | 直接写时间值 |
| L3 功能 | `src/functional-test`，RestAssured + 随机端口 | 全部接口契约、会话规则、初始化命令的进程内调用 | 测试源集里的 `@Primary MutableClock` |
| L4 前端组件 | Vitest + RTL + MSW | 登录页、守卫、应用壳、401 通知 | 用例直接给定接口响应 |
| L5 端到端 | Playwright + Chromium | 登录到登出的完整路径、浏览器里的凭据可见性、保持登录 | 不做时间推进 |
| L6 部署冒烟 | 人工 | `init-admin` 用真实 jar 执行、停止服务后的存活检查 | — |

- 带时间的场景只在 L3 验证（L1 覆盖纯计算部分）。真实浏览器里等 30 分钟不现实，也不稳定。
- 测试命名 `test_{预期行为}_when_{条件}`，一个测试一个行为，按准备 / 操作 / 断言三段写（沿用基线分支 AGENTS.md 的约定）。
- 测试账号只能通过初始化服务或仓储夹具创建，没有建用户的接口。
- **清理数据只能删 `user_account` 和 `login_session` 两张表**，不能删 `admin_init_lock`：没有那一行，`FOR UPDATE` 查不到记录，初始化会直接抛异常。原先的 `TruncateDatabaseService` 按元数据清空库里全部表，连同 Liquibase 记录表一起清，已随示例删除，新测试基类不复用它。

**需求 → 验证层级**

| 能力 | 需求数 / 场景数 | 承担的层 |
| --- | --- | --- |
| account-authentication | 10 / 17 | L1（密码规则、规范化）、L2（唯一约束）、L3（登录、初始化）、L4 / L5（登录页） |
| login-session | 8 / 15 | L3（全部时间与多会话场景）、L4（守卫与失效提示）、L5（浏览器凭据、保持登录） |
| service-liveness | 1 / 4 | L3（一致性、不留数据、响应内容）、L5 / L6（服务停止） |
| auction-demo | 1 / 2 | L3（401 / 404）、L5 |

逐场景的对应关系在 `tasks.md` 5.4 落档。17 个登录场景里「邮箱忽略大小写后唯一」这条在本卡只能验证到 L2 的唯一约束，端到端延后到用户管理卡。

### D-14 多实例

会话在数据库里，任何实例都能校验，不需要粘性会话，Cookie 也不绑 Domain。实例之间的时钟偏差会让空闲时限出现同等幅度的误差，列入风险。

## Risks / Trade-offs

| 风险 | 影响 | 缓解 |
| --- | --- | --- |
| Spring Boot 2.3.3 不是官方支持 JDK 17 的版本 | 某个尚未用到的功能在 JDK 17 上出问题 | 探针 4 已覆盖启动、安全链、JPA、Liquibase；D-4 规定遇到解不了的失败就停下回报，不自行升 Boot |
| `./gradlew clean build` 没在 7.6.4 上跑过 | CI 的第一条命令可能失败 | 任务 0.4 第一件事就是跑它并留档 |
| `jcenter()` 已停止服务，目前靠跳转 | 依赖解析随时可能失败 | 解析失败就删掉这一行，`mavenCentral()` 已声明；探针当天还能解析新依赖 |
| 主配置真实启动、MySQL 上的 Liquibase 都没验证 | dev 部署时才暴露 | 上 sit 前先在 dev 演练；迁移账号需要建表权限 |
| 关闭 CSRF | 若有跨站请求能带上 Cookie 和 JSON 体，则可被伪造登录 | `SameSite=Strict`、没有 CORS 配置、登录要求 JSON content-type，三者任一成立即不可利用；用测试守住后两条 |
| BCrypt 每次登录约占几十毫秒 CPU | 被用来做资源消耗 | 输入长度设上限；限流不在本卡范围（见 Open Questions） |
| 登录失败不锁定 | 可被在线猜测 | 这是 G1 的既定取舍；可由后续的操作记录卡补审计 |
| 会话 Cookie 可能被浏览器恢复 | 关闭浏览器后会话可能延续 | 12 小时上限 |
| TLS 在反向代理卸载时 `request.isSecure()` 为假 | Cookie 缺 `Secure` | 部署需设置 `server.forward-headers-strategy`（见 Open Questions） |
| 修改 `ControllerAdvice` 的兜底行为 | 500 的响应文案变化 | 现在只有本卡的接口，没有调用方依赖旧文案 |
| 引入 Spring Security 的默认响应头 | 所有响应多出 `Cache-Control`、`X-Frame-Options` 等 | 后端不提供页面，无影响；登录响应本来就需要 `no-store` |
| 探针证据来自临时代码 | 真实实现可能有不同结果 | 所有结论标注「S3 探针」，S4 在任务 0.2、0.4 重测 |
| 前端测试依赖的版本组合没验证 | 组件测试搭不起来 | 任务 4.1 先只搭基线并用一个冒烟用例验证，再做功能 |
| 卡片未连接代码仓库 | S4 无法推送分支 | 需求会话需先在卡片上关联仓库（见报告） |

**主动放弃的**

- 不升 Spring Boot：短期风险小，长期技术债，由单独的卡处理。
- 不给示例加归档分支：省掉流程成本，代价是需要知道去哪个提交找。
- 会话清理是惰性 + 定时，不是实时：过期后到被删除之前，表里会留少量死行，不影响正确性。

## Migration Plan

**上线顺序**（dev → sit → uat，同一制品）

1. 部署制品。应用启动时执行迁移，新建 3 张表和 Liquibase 的记录表。只新增，不改不删已有的表。
2. 在该环境执行一次 `init-admin`，由执行人当场输入密码。
3. 用这个账号登录一次，确认可用。

**配置变化**：只有主 `application.yml` 里新增的 `spring.liquibase.change-log` 一项。不新增环境变量、功能开关、中间件。

**数据迁移**：无业务数据需要迁移。已部署库里的拍卖表原地保留，是否清理由库的管理方另行决定。

**回滚**：重新部署上一个制品即可。新表与 Liquibase 记录表留在库里，对旧制品没有影响（旧制品没有 `spring.liquibase` 配置）。changeset 里写了 `--rollback`，只用于开发库手工回退。回滚后拍卖示例的匿名访问会恢复，回滚决定需要考虑这一点。

## Open Questions

以下问题不阻塞任务，可以到部署演练时再定：

1. 部署拓扑：TLS 在哪里卸载、是否有反向代理、运行几个实例。答案决定 `server.forward-headers-strategy` 的取值。
2. 已部署库里的拍卖表是否清理。
3. springfox 是否保留。本卡让它只要求登录的路径可见，不影响功能。
4. 是否需要登录限流。
