# tasks：add-login-session

共 29 条任务、6 个任务组。每组末尾用自己的测试收口，测试不通过不进入下一组。
分支与基线见 `design.md` D-1，遇挫规则见 D-4。

## 0. 落位与基线

- [x] 0.1 从 `origin/feat/ai4se-demo-baseline`@`5d2b5a2` 拉出分支 `feat/add-login-session`，把 `proposal.md`、`g1-review.md`、`specs/`、`design.md`、`tasks.md` 原样放进 `openspec/changes/add-login-session/`。验证：`git status --short` 只有 `openspec/` 下的文件；`ls openspec/changes/add-login-session/specs/*/spec.md` 列出 4 个文件。
- [x] 0.2 在改动任何代码前，用 JDK 17 跑一遍基线并把输出存到 `evidence/baseline-before.log`：后端 `./gradlew --version`、`./gradlew clean build`；前端 `pnpm install --frozen-lockfile`、`pnpm build`。验证：日志在；后端预期失败（Lombok `IllegalAccessError`），前端结果如实记录，与 S3 探针的出入写进提交说明。
- [x] 0.3 撤出拍卖示例，删除清单见 D-2。删之前把 5 个控制器里的全部接口路径抄进 `evidence/removed-auction-endpoints.txt`。验证：`git grep -n -i auction -- backend/src frontend/src | grep -v "package com.tw.auction"` 无输出。（已知例外：验证命令剩余 6 行为 D-2 保留包名的 import 与主配置库名，见 evidence/0.3-removal.txt；待 G2 确认）
- [x] 0.4 工具链最小修复，只改 wrapper 的 `distributionUrl`（7.6.4）和 `build.gradle` 的 Lombok 版本（1.18.30），并加上 `spring-boot-starter-security`。验证：`./gradlew --version` 显示 JVM 17 与 Gradle 7.6.4；`./gradlew clean build` 通过，输出存 `evidence/baseline-after.log`。
- [x] 0.5 迁移基线：新建 `db/changelog/master.xml`，主配置和测试配置都写 `spring.liquibase.change-log`，删除 `master-test.xml` 和测试配置里 `odb.` 记录表的覆盖项。验证：新增冒烟测试 `test_contextLoads_when_migrationsApplied` 通过，且 H2 的 `INFORMATION_SCHEMA.TABLES` 里能查到 Liquibase 记录表。

**本组测试**：0.4 的 `clean build` 与 0.5 的冒烟测试。两者都通过，才说明基线在 JDK 17 上可构建、可启动。

## 1. 账号与会话存储

- [x] 1.1 新增 changeset，按 D-7 建三张表和两个索引，带 `--rollback`。验证：冒烟测试仍然通过；`INFORMATION_SCHEMA.TABLES` 里有三张表，`INFORMATION_SCHEMA.INDEXES` 里有 `UK_USER_ACCOUNT_EMAIL`、`IDX_LOGIN_SESSION_ACCOUNT`、`IDX_LOGIN_SESSION_EXPIRES`；`SELECT COUNT(*) FROM admin_init_lock` 等于 1。
- [x] 1.2 写 `PasswordPolicy` 与 `EmailNormalizer`，各配表驱动单元测试。验证：合法输入（`Abcd1234`、含符号的 64 位、大小写与数字混排）通过，`abc`、全小写、无数字、含空格、7 位、65 位、含制表符被拒；`"  A@B.COM "` 规范化为 `a@b.com`，超出 254 位被拒。
- [x] 1.3 写 `UserAccount`、`LoginSession` 两个实体和对应仓储。验证（L2）：插入两个只有大小写或首尾空格不同的邮箱，第二个抛 `DataIntegrityViolationException`；按 SHA-256 摘要能查到会话，按原始令牌查不到。
- [x] 1.4 写 `SessionExpiryPolicy`，配单元测试，直接传入时刻。验证：未保持登录时第 20 分钟操作后到第 45 分钟仍有效；31 分钟无操作过期；满 12 小时过期；保持登录第 30 天内有效、超过 30 天过期；`last_seen_at` 落后 30 秒不刷新、落后 61 秒刷新。

**本组测试**：`./gradlew test`。1.2、1.4 是纯单元测试，1.1、1.3 走 H2。

## 2. 认证与会话

- [x] 2.1 按 D-5 写安全配置、Cookie 会话过滤器和 `UserDetailsService` bean，注册 `Clock`，登录接口先返回 503 占位。验证（L3）：`GET /api/health/liveness` 未登录 200；`GET /api/auth/me` 未登录 401 且响应体为 `{"error_code":"unauthenticated",…}`；带有效会话访问不存在的路径得 404；启动日志里没有 `Using generated security password`；响应里没有 `WWW-Authenticate`。
- [x] 2.2 写密码哈希与登录服务。验证（L1 + L3）：同一密码两次哈希结果不同、长度都是 60；对不存在的邮箱，哑哈希校验确实执行了一次（用计数的替身编码器断言）。
- [x] 2.3 按 D-6、D-8 写登录接口。验证（L3）：200 的响应体为 `{id, email, displayName}`；保持登录的 `Set-Cookie` 含 `Path=/; Max-Age=2592000; HttpOnly; SameSite=Strict`，未保持登录的不含 `Max-Age`；邮箱不存在、密码错误、账号停用三种失败的响应体字节相同；连续 10 次密码错误后第 11 次用正确密码登录成功；用 `abc` 登录得 401 且文案是统一的；缺字段和非 JSON 请求得 400 `invalid_parameter`；已登录状态再登录，旧 Cookie 随即失效。
- [x] 2.4 写 `me` 与登出。验证（L3）：`me` 返回当前账号的 `id`、`email`、`displayName`；登出得 204 且 `Set-Cookie` 的 `Max-Age=0`；登出后 `me` 得 401；另一处登录的会话不受这处登出影响；没有会话时登出也是 204。
- [ ] 2.5 按 D-7 接入有效期计算、`last_seen_at` 刷新、惰性删除和每小时定时清理，用 `MutableClock` 推进时间。验证（L3）：第 29 分钟操作 200、第 31 分钟 401；第 20 分钟操作一次后第 45 分钟仍 200；登录后 11 小时 59 分钟 200、12 小时零 1 分 401；保持登录第 29 天 200、第 30 天零 1 分 401；一处过期不影响另一处；过期会话的行已从 `login_session` 删除；连续操作 10 次，`last_seen_at` 最多被写一次。
- [ ] 2.6 停用账号对已有会话的影响。验证（L3）：登录后用夹具直接把 `enabled` 改为 false，随后的 `me` 仍是 200，重新登录得 401，空闲超时后 `me` 得 401。
- [ ] 2.7 按 D-6 改 `ErrorCode` 和 `ControllerAdvice`。验证（L3 + 日志断言）：解析异常得 400 且响应体不含请求原文；人为抛出的异常得 500，响应文案是固定值；用 `ListAppender` 收集登录成功、登录失败、解析异常三条路径的日志，断言都不含密码原文和请求体。
- [ ] 2.8 按 D-10 写存活检查。验证（L3）：调用 100 次，每次都是 200 且响应体恰为 `{"status":"UP"}`；调用前后 `user_account`、`login_session`、`admin_init_lock` 的行数不变；响应头里没有任何业务信息。

**本组测试**：`./gradlew clean build`。2.3 到 2.6 是接口契约和会话规则的主体，每条任务写完即跑对应的功能测试。

## 3. 首个管理员初始化

- [ ] 3.1 按 D-9 写 `InitAdminService`。验证（L2）：首次执行成功，库里恰有 1 行账号，`enabled` 和 `is_system_admin` 都为 true；再执行被拒且行数不变；两个线程同时执行，恰好一个成功；邮箱已被使用、密码不符规则、两次密码不一致、输入不完整各被拒，且均无写入；存进库的是哈希而不是原文。
- [ ] 3.2 按 D-9 写命令行入口，并给 `SwaggerConfig` 加 Web 条件。验证（L3，进程内以 `WebApplicationType.NONE` 启动并喂入标准输入）：首次退出码 0；再次执行退出码 2；标准输出和标准错误都不含密码；同时验证 Web 方式启动不受影响。
- [ ] 3.3 全链路。验证（L3）：初始化之后，直接用刚才的邮箱和密码登录得 200，`me` 返回的 `displayName` 是初始化时输入的姓名。

**本组测试**：`./gradlew clean build`，加上一次真实 jar 的人工冒烟：`printf '姓名\n邮箱\n密码\n密码\n' | java -jar build/libs/*.jar init-admin`，退出码和输出存 `evidence/init-admin-smoke.log`。

## 4. 前端：登录页与守卫

- [ ] 4.1 按 D-12 加测试依赖和 `test`、`test:e2e` 脚本，更新 lockfile。验证：一个针对现有首页的冒烟用例 `pnpm test` 通过；`pnpm build` 仍然通过；`pnpm install` 没有未声明的 peer 依赖警告。
- [ ] 4.2 在 `shared/api/http` 加未认证响应的通知机制。验证（L4）：401 且 `error_code` 为 `unauthenticated` 时订阅者被调用一次；`invalid_credentials`、400、500 不触发；没有订阅者时不报错。
- [ ] 4.3 按 D-12 写登录表单。验证（L4）：邮箱、密码、保持登录、登录按钮四项都在；空提交显示提示且没有发出请求；登录失败显示服务端文案、密码框被清空、邮箱保留；提交期间按钮禁用；页面里没有找回密码的入口。
- [ ] 4.4 写会话状态与 `RequireAuth` 守卫。验证（L4）：未登录打开 `/` 被带到 `/login`；`me` 返回 200 时渲染子页面；登录后被带回原来的页面；已登录状态下收到 401，跳到登录页并显示「登录已失效，请重新登录」；`from` 是外部地址或 `//host` 时回到 `/`；`shared` 目录下没有对 `features` 的引用（`grep -r "features/" frontend/src/shared` 无输出）。
- [ ] 4.5 把脚手架首页改成登录后的壳。验证（L4）：显示当前登录人的姓名和登出入口；点击登出调用登出接口后被带到 `/login`；脚手架的示例文案不再出现。

**本组测试**：`pnpm test` 与 `pnpm build`。`features` 与 `pages` 的任务在 4.2 完成后可以并行。

## 5. 端到端与收口

- [ ] 5.1 起 Playwright 冒烟：启动后端和构建后的前端，用初始化命令造出账号。验证（L5）：登录后首页显示姓名；刷新页面仍是登录状态；登出后回到登录页，后退到首页仍被带到登录页。
- [ ] 5.2 在浏览器里验证凭据与保持登录。验证（L5）：登录后 `document.cookie` 里没有 `AUTH_SESSION`，`localStorage` 和 `sessionStorage` 里没有任何凭据；未保持登录时关闭再打开浏览器落到登录页，保持登录时仍是登录状态；两个浏览器上下文一处登出另一处不受影响；直接打开深链接，登录后回到该页面。
- [ ] 5.3 确认拍卖示例已退出、存活检查端到端可用。验证：对 `evidence/removed-auction-endpoints.txt` 里的每个路径，未登录得 401、登录后得 404；`curl -s <host>/api/health/liveness` 返回 `{"status":"UP"}`；停掉后端后同一命令失败。命令与输出存 `evidence/e2e-removed-and-liveness.log`。
- [ ] 5.4 全量回归与对照留档：`./gradlew clean build`、`pnpm test`、`pnpm build` 全绿。验证：产出 `evidence/scenario-coverage.md`，对 38 个场景逐条写明承担它的测试名；「邮箱忽略大小写后唯一」标注「本卡只验证到唯一约束，端到端延后到用户管理卡」。

**本组测试**：5.4 就是本组的收口，也是交付给验收的测试证据。
