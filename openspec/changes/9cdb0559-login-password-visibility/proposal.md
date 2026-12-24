## Why

财务用户在手机或电脑登录时需要核对刚输入的密码，但 `release/v0.1.0` 的登录页只有掩码输入框：`frontend/src/features/auth/ui/LoginForm.tsx` 的密码输入固定 `type="password"`，用户无法在提交前临时查看自己输入的内容，容易因不可见输入出错而反复试错。

需求工作台核对：按本卡事项构造 `LoginPasswordVisibility` 候选模型（`hidden`/`visible` 两态、切换与提交/失败/重入复位迁移、`UNIQUE` 裁决、PRD 验收条目），`validate_requirement_model` 返回 `status: "passed"`、`assignments: 2`、`findings: []`、`complete: true`；`query_requirement_code_graph` 返回 `unindexed`，未作为证据。现状证据以 `weikunzl/test-ai-workforce-v2` 的 `release/v0.1.0`（`ccfa12acf96af3c7c2f8e036d735d26581b55a4e`）源码直接核对为准。

本卡是既有登录能力的交互增量：为密码输入增加临时显示/隐藏切换，不改变登录、会话、安全与持久化边界。

## What Changes

- 在 `LoginForm` 的密码输入行内新增切换控件：默认隐藏（`type="password"`），用户通过鼠标、触屏、键盘激活后在同一受控输入元素上切换为明文（`type="text"`）/恢复掩码；切换保留已输入的原始值、不提交表单、不触发校验、不发起任何请求。
- 切换控件为原生 `type="button"`，采用内联眼睛图标与动态可访问名称「显示密码」/「隐藏密码」，`aria-controls="login-password"`，图标 `aria-hidden`；桌面 1280px 与窄屏 375px/320px 下与输入框同一行、互不遮挡、无横向滚动、触控目标不小于 44×44px，并具备悬停/按下/焦点/禁用可见状态。
- 在提交触发时立即恢复隐藏：校验失败保留掩码输入、登录失败沿用既有错误提示与密码清空/邮箱保留逻辑、提交中禁用输入与切换按钮；成功跳转、登出、会话失效、刷新、重新进入或历史重挂载后默认隐藏。
- 保持既有受控输入属性与行为：`id="login-password"`、`name="password"`、`autoComplete="current-password"`、标签「密码」、`keepLogin`、校验顺序、重复提交保护、回跳与错误处理均不变；明文态禁用移动端自动大写/自动更正/拼写检查。
- 处理测试定位兼容：针对 Playwright `getByLabel("密码")` 默认子串匹配与新增「显示密码/隐藏密码」按钮名称冲突的风险，以精确匹配或等价定位做最小测试辅助调整；不改产品可访问语义与既有行为。
- 明确排除：不新增密码或可见性状态的持久化、日志、console、遥测、接口、服务端字段或依赖；不默认显示、不记住显隐偏好、不做密码管理/复制/找回/强度提示；不改后端、数据模型、认证与会话状态机、路由和首页。

## Capabilities

- `account-authentication`: 新增登录页密码输入的临时显示与隐藏切换、默认隐藏与各状态复位、桌面/窄屏可用性与键盘/读屏语义；不改变既有邮箱密码登录、失败提示、凭据不落页面可读存储等行为。

## Impact

- 影响前端 `frontend/src/features/auth/ui/LoginForm.tsx` 及其组件测试、`frontend/e2e/` 登录辅助与新增/扩展用例（仅测试辅助定位与新增用例），必要时 `frontend/src/pages/login/` 密码行最小配合与 `frontend/src/app/globals.css` 的局部样式（含抑制目标浏览器重复原生显隐图标）。不新增依赖、图标库或新页面，沿用 React 19 + TypeScript + Tailwind 4 + FSD 约定。
- 认证 API、请求/响应契约、`AuthContext`、路由守卫、会话存储、后端、数据库/迁移、配置与部署流水线均不变；不产生新的网络请求或持久化写入。
- 主要风险：切换误触发表单提交或增加请求、提交/失败/重入后未复位导致明文残留、窄屏按钮遮挡输入或溢出、动态名称与既有 `getByLabel("密码")` 定位冲突、移动端明文态被自动更正、Edge 原生显隐图标重复、验证截图/报告泄露凭据。分别通过状态机与事件断言、同元素受控输入与复位规则、44×44 固定布局与预留内边距、精确定位调整、输入属性约束、局部样式与合成数据/报告扫描缓解。完整方案取舍、桌面与窄屏示意、状态变化与风险清单见 `design.md`。
- G1 阶段交付本变更目录下 `.openspec.yaml`、`proposal.md`、`design.md`、`tasks.md` 与工作区 `PRD.md`；目标能力 `account-authentication` 的增量 `specs/<capability-path>/spec.md` 与详细 AC 由 G1 通过后的研发交付（S2）阶段按 PRD 场景细化补齐，本阶段不代替。
