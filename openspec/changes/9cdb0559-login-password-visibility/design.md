## Context

- 卡片：`9cdb0559e6cd5885ad31593c4fce6e33`「登录页支持显示和隐藏密码」；仓库基线：`weikunzl/test-ai-workforce-v2` 的 `release/v0.1.0`（`ccfa12acf96af3c7c2f8e036d735d26581b55a4e`）。本机克隆 `main`（`6d4de9b`）与 `release/v0.1.0` 的差异不涉及 `LoginForm.tsx`、`LoginPage.tsx`、`AuthContext.tsx`、`http.ts` 与 `globals.css`；本设计以 `release/v0.1.0` 源码为准。
- 现状证据（逐文件核对）：
  - `frontend/src/features/auth/ui/LoginForm.tsx`：React 受控表单状态 `{ email, password, keepLogin }`；密码输入为 `<input id="login-password" name="password" type="password" autoComplete="current-password" value={form.password} onChange={(e) => update("password", e.target.value)} disabled={submitting} />`，上方 `<label htmlFor="login-password">密码</label>`；提交时先 `validate()`（「请填写邮箱和密码 / 请填写邮箱 / 请填写密码」），`submitting` 期间禁用邮箱、密码、保持登录与提交按钮；失败时 `setError(getServerMessage(err))` 并 `setForm(prev => ({ ...prev, password: "" }))`；无任何显示/隐藏控件、无存储、无日志。
  - `frontend/src/pages/login/ui/LoginPage.tsx`：`<main className="mx-auto flex min-h-screen max-w-sm flex-col justify-center gap-6 px-6 py-16">`，含 `h1`「登录」、`redirectState?.reason === "expired"` 时的 `role="alert"`「登录已失效，请重新登录」与 `LoginForm`；路由切换时卸载/重挂载。
  - `frontend/src/features/auth/api/index.ts` 与 `frontend/src/shared/api/http.ts`：`login()` 仅 `POST /api/auth/login` 发送 `{ email, password, keepLogin }`，注释明确「页面不保存任何凭据」；无日志/遥测。
  - `frontend/src/app/globals.css`：定义 `--surface: #f8fafc`、`--text: #0f172a`、`--accent: #2563eb` 与页面背景；`frontend/package.json` 无图标库；技术栈 React 19 + TypeScript + Tailwind 4 + Vitest/Testing Library/MSW + Playwright（`reporter` 含 `html`，输出 `playwright-report/index.html`）。
  - 既有回归锚点：`LoginForm.test.tsx`（默认 `type="password"`、校验、失败提示与清空密码、提交中禁用、请求体、无找回/重置入口）、`App.test.tsx`、`HomePage.test.tsx`、`frontend/e2e/login-flow.ts`（`loginForm.password = page.getByLabel("密码")`，Playwright 默认子串匹配）、`login-session.smoke.spec.ts`、`session-in-browser.spec.ts`。
- 需求工作台核对：`validate_requirement_model` 对 `LoginPasswordVisibility` 候选模型返回 `passed`（`assignments: 2`、`findings: []`、`complete: true`）；`query_requirement_code_graph` 返回 `unindexed`，未采信；本设计不改变 `AuthContext`、路由与接口契约，只调整登录表单密码输入表现层。

## Goals / Non-Goals

### Goals

1. 登录页密码默认掩码；用户可用鼠标、触屏、键盘临时显示自己输入的内容、核对后重新隐藏，切换过程中输入值逐字符保留且不提交表单、不触发校验或请求。
2. 桌面（1280×800 级别）与窄屏（375×812、最小 320×568）下，密码输入与切换控件同一行、互不遮挡、无横向滚动，触控目标 ≥44×44 CSS px，切换前后无布局位移。
3. 键盘与读屏可识别：Tab 顺序清晰、可见焦点环、按钮可访问名称随状态在「显示密码」/「隐藏密码」间表达当前动作，图标不重复朗读，不新增朗读密码值的区域。
4. 提交触发即恢复隐藏；校验失败、登录失败、提交中、成功跳转后再进入、登出、会话失效、刷新与历史重挂载等路径均保持/恢复隐藏，并完全沿用既有错误文案、密码清空、邮箱保留、保持登录、回跳与会话行为。
5. 隐私与范围：可见性仅是组件内临时状态；不新增密码或可见性持久化、日志、console、遥测、接口、服务端字段或依赖；验证材料仅使用合成数据，不含真实凭据。
6. 为下游研发交付提供可直接落地的 DOM、状态迁移、尺寸/颜色/状态规格、可访问名称与兼容定位处理，以及可验证的场景追溯。

### Non-Goals

- 不做后端、接口、数据模型、数据库/迁移、认证/会话/授权状态机、路由守卫、`AuthContext`、HTTP 客户端、配置或部署变更。
- 不做默认显示、显隐偏好持久化、全局显示设置、浏览器原生显隐作为唯一方案。
- 不做密码生成、强度提示、复制密码、显示已保存密码、找回/重置入口、大写锁定提示或密码管理能力。
- 不新增 UI/图标库、依赖或外部资源；不重做登录页整体视觉、首页或业务页面；不改邮箱、保持登录、登录按钮的既有行为与文案（仅允许为容纳 44px 控件对输入框最小高度/内边距做样式对齐）。
- 不在本阶段实现代码或测试、不申请 G2、不代批 G1；不提前在 G1 目录编写增量 `spec.md`（由 S2 按仓库 OpenSpec 约定补齐）。

## Decisions

### D1 业务解释与控件方案取舍

| 备选 | 处理 | 结论与依据 |
| --- | --- | --- |
| 解释 A：现有密码输入框内联临时显隐 | 同一受控 `<input>` 切换 `type="password"/"text"`，组件内布尔状态 | **采用**。与「临时查看自己输入的密码，核对后重新隐藏」「切换时保留输入，不提交表单」「再次进入默认隐藏」逐条一致，状态最少、无新暴露面 |
| 解释 B：弹窗/预览区回显 | 独立明文容器 | 不采用。明文进入第二处 DOM/界面且更易残留，增加焦点陷阱与窄屏布局成本，超出「仅调整前端交互」 |
| 解释 C：默认显示/记住显隐偏好/仅靠浏览器原生 | 持久偏好或原生控件 | 不采用。违反「默认隐藏」「再次进入默认隐藏」「不新增密码持久化」；原生控件跨浏览器不可控且不能保证键盘/读屏语义 |
| 解释 D：扩展密码管理（强度、复制、找回） | 一并增加入口 | 不采用。既有测试明确断言无找回/重置入口，`account-authentication` 与业务背景将相关能力划归其他范围；复制会主动扩大明文暴露 |

| 控件方案 | 形态 | 结论与依据 |
| --- | --- | --- |
| 方案 1：输入框内右侧内联图标按钮（推荐） | 按钮固定在输入框右侧预留区，睁眼/闭眼图标切换，可访问名称随动作变化 | **采用**。位置紧邻输入、窄屏不额外占宽、无布局位移、符合常见预期；44×44 触控目标可稳定实现 |
| 方案 2：输入框右侧外置文字按钮 | 「显示密码/隐藏密码」并排 | 不采用。320px 视口内容区约 272px，文字按钮约 90px 会把输入区压到约 170px；换行则破坏字段归属并抖动。仅作图标可用性验证失败时的备选 |
| 方案 3：输入框下方独立复选框 | 第二个 checkbox | 不采用。与「保持登录」相邻易被误解为「记住密码」，占垂直空间且距输入框远 |
| 方案 4：长按临时显示 | 按住显示、松开隐藏 | 不采用。触屏专属，鼠标/键盘与读屏难以等价操作，按住/失焦边界复杂 |

### D2 DOM 结构与受控输入决策

- **保持单一输入元素**：继续使用现有 `<input id="login-password" name="password" autoComplete="current-password" value={form.password} onChange={(e) => update("password", e.target.value)} disabled={submitting} />`，仅把 `type` 绑定为 `passwordVisible ? "text" : "password"`，不拆成两个输入框、不改变 `key`、不条件渲染替换，确保输入值、光标/选区、自动填充状态与校验逻辑不被重置。
- **新增组件内状态**：`const [passwordVisible, setPasswordVisible] = useState(false);`（初始隐藏）。不放入 `AuthContext`、不写入任何存储/URL/全局状态。
- **密码行结构（示意，样式可等价实现）**：

```tsx
<div className="flex flex-col gap-1">
  <label htmlFor="login-password" className="text-sm font-medium text-slate-700">
    密码
  </label>
  <div className="relative">
    <input
      id="login-password"
      name="password"
      type={passwordVisible ? "text" : "password"}
      autoComplete="current-password"
      autoCapitalize="none"
      autoCorrect="off"
      spellCheck={false}
      value={form.password}
      onChange={(e) => update("password", e.target.value)}
      disabled={submitting}
      className="min-h-11 w-full pr-12"
    />
    <button
      type="button"
      aria-label={passwordVisible ? "隐藏密码" : "显示密码"}
      title={passwordVisible ? "隐藏密码" : "显示密码"}
      aria-controls="login-password"
      disabled={submitting}
      onClick={() => setPasswordVisible((visible) => !visible)}
      className="absolute inset-y-0 right-0 inline-flex w-11 min-h-11 items-center justify-center rounded-r-md text-slate-600 hover:bg-slate-100 hover:text-slate-900 active:bg-slate-200 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-600 disabled:cursor-not-allowed disabled:text-slate-500 disabled:hover:bg-transparent"
    >
      {passwordVisible ? <EyeOffIcon aria-hidden="true" focusable="false" className="size-5" /> : <EyeIcon aria-hidden="true" focusable="false" className="size-5" />}
    </button>
  </div>
</div>
```

- **图标**：组件内联 SVG（20×20、`stroke="currentColor"`，睁眼/斜线眼各一份），不引入图标库、不请求外部资源；图标 `aria-hidden="true"`、`focusable="false"`，仅作视觉呈现，名称由按钮提供。
- **原生按钮语义**：`type="button"`，不写 `form` 属性，不绑定提交处理；`onClick` 只翻转可见性。Enter/Space 在按钮上触发原生 click（不提交表单）；输入框内按 Enter 仍按既有原生方式触发 `form onSubmit`。
- **保持原焦点语义**：不拦截 `mousedown`/`pointerdown` 默认行为；鼠标点击后焦点按原生行为落到按钮，键盘 Tab 聚焦按钮后 Space/Enter 切换且焦点留在按钮便于连续切换；触屏点击行为交给浏览器。需要继续编辑时回到输入框，Enter 在输入框内仍提交。
- **移动端保护**：明文态可能触发系统自动大写/自动更正/拼写检查，输入框增加 `autoCapitalize="none"`、`autoCorrect="off"`、`spellCheck={false}`（不改变 `autoComplete`/`name`/`id`，不影响密码管理器与自动填充）。
- **浏览器原生显隐图标去重**：Windows Edge/部分 Chromium 会为 `input[type="password"]` 渲染原生眼睛（`::-ms-reveal`），与应用按钮重叠形成两个控件；在 `globals.css` 增加局部规则 `#login-password::-ms-reveal { display: none; }`（不改 `type` 与自动填充逻辑），使界面只保留本卡唯一可访问切换按钮。

### D3 状态模型与迁移

状态字段：`passwordVisible: boolean`（初值 `false`）；`submitting: boolean`（既有）；`form.password: string`（既有）；按钮状态由 `passwordVisible`、`submitting` 派生。

| 事件 | 前置条件 | `passwordVisible` 变化 | 输入框 `type` | 输入值 | 按钮可访问名称 / 可操作 | 网络与表单 |
| --- | --- | --- | --- | --- | --- | --- |
| 首次挂载（进入登录页） | — | `false` | `password` | 空 | 「显示密码」/ 可操作 | 无请求 |
| 输入/删除字符 | — | 不变 | 不变 | 受控更新 | 不变 | 无请求 |
| 激活切换按钮（点击/触屏/Space/Enter） | `submitting=false` | `true ↔ false` | `password ↔ text` | **完全不变** | 名称随状态切换 / 可继续操作 | 不提交、不校验、无请求 |
| 激活切换按钮 | `submitting=true` | 不变（按钮 `disabled`） | `password`（提交时已复位） | 不变 | 仍为「显示密码」但 `disabled` | 无 |
| 触发提交（点击「登录」/输入框 Enter） | 任意 | 立即置 `false`（在校验与请求之前） | `password` | 不变，供校验/请求使用 | 「显示密码」；`submitting` 置真后禁用 | 若校验通过仅一次 `POST /api/auth/login` |
| 校验失败 | — | `false` | `password` | 保留原掩码值 | 「显示密码」/ 可操作 | 无请求，既有 `role="alert"` 校验提示 |
| 提交中 | `submitting=true` | `false` | `password` | 不变 | `disabled`，不可激活 | 登录按钮 `aria-busy` 保持既有 |
| 登录失败（401/服务端/网络） | 请求失败 | `false` | `password` | 既有逻辑清空为 `""`，邮箱、保持登录保留 | 「显示密码」/ 可操作 | 既有错误文案，`role="alert"` |
| 登录成功 | 请求成功 | 组件卸载 | — | — | — | 既有 `onSuccess` → 跳转目标 |
| 再次进入登录页（登出、会话失效 401、刷新、重新打开、历史前进/后退重挂载） | 新挂载 | `false` | `password` | 空 | 「显示密码」/ 可操作 | 页面级既有行为不变 |
| 浏览器自动填充密码 | 挂载后 | `false` | `password` | 由浏览器填入受控值 | 「显示密码」/ 可操作 | 不改变自动填充属性与行为 |

**提交复位实现顺序（`handleSubmit`）**：

1. `event.preventDefault();` 后若 `submitting` 直接返回（既有重复提交保护不动）。
2. 立即 `setPasswordVisible(false)`；随后执行既有 `validate()`——失败则 `setError(prompt)` 并返回（密码值保留、已掩码、按钮回到「显示密码」）。
3. 校验通过：`setSubmitting(true)`、`setError(null)`，用**未修改的** `form.password` 构造 `{ email, password, keepLogin }` 调用 `signIn`。
4. 成功：`onSuccess?.(user)`（页面跳转/卸载）；失败：`setError(getServerMessage(err))` 且 `setForm(prev => ({ ...prev, password: "" }))`（隐藏状态已为 `false`，如需防御可在失败分支再次置 `false`，幂等）；`finally` 恢复 `submitting=false`。
5. 不新增 `useEffect` 持久化、不读写 storage、不写 URL、不打印密码。

### D4 布局规格与示意图

#### 尺寸与断点

| 项目 | 规格 | 说明 |
| --- | --- | --- |
| 页面容器 | 沿用 `LoginPage`：`max-w-sm`（384px）水平居中、`px-6`（左右各 24px）、`py-16`、`gap-6` | 不改登录页结构与标题/失效提示 |
| 密码字段结构 | label 在上（既有字号/颜色）；下方 `div.relative` 包住输入与绝对定位按钮 | 不改 label 关联 |
| 输入框 | `w-full`、`min-h-11`（≥44px）、`pr-12`（右内边距 48px） | 右侧 48px 为 44px 按钮 + 4px 间隙，文本不进入按钮区域；超长密码在输入框内水平滚动，不顶到图标下 |
| 切换按钮 | 绝对定位 `right-0; top-0; bottom-0`，宽 44px、高 ≥44px（触控目标 44×44 CSS px） | 固定尺寸，切换状态不改变按钮宽高与输入框宽度，无布局位移 |
| 图标 | 20×20px 内联 SVG，居中 | 睁眼（隐藏态，表示可「显示密码」）/ 带斜线眼（可见态，表示可「隐藏密码」） |
| 窄屏（320–639px） | 320px 视口：内容宽 320 − 48 = 272px；输入文本可用宽约 222px（扣除 `pr-12` 与边框）；按钮仍为 44×44 与输入框同一行 | 不换行、不隐藏按钮、不压缩触控区；`scrollWidth <= innerWidth`，无横向滚动 |
| 平板/桌面（≥640px，重点 1280×800） | 登录页保持 `max-w-sm` 居中单列；密码行尺寸同上 | 两侧留白自然增加；输入/错误提示/失效提示宽度受 `max-w-sm` 约束，无溢出 |
| 表单一致性与提示 | 邮箱、密码输入框统一 `min-h-11` 样式；错误提示 `role="alert"` 与会话失效提示保持既有文案与自然换行 | 不改变校验、提交按钮行为与顺序 |
| 焦点环 | `outline: 2px solid #2563EB; outline-offset: 2px`（`focus-visible`） | 包装容器 `overflow: visible`，不裁切焦点环；窄屏右侧距视口边缘 24px，焦点环不触发横向滚动 |

#### 桌面示意（1280×800，默认隐藏态）

```text
┌────────────────────────────────────────────────────────────────────┐
│                    视口 1280×800（页面既有渐变背景）                 │
│                                                                    │
│                  ┌──────────────────────────────┐                  │
│                  │ (max-w-sm = 384px，左右居中)  │                  │
│                  │                              │                  │
│                  │ 登录                          │  ← h1 既有      │
│                  │                              │                  │
│                  │ [会话失效时：既有提示，自然换行] │                  │
│                  │                              │                  │
│                  │ 邮箱                          │                  │
│                  │ ┌──────────────────────────┐ │  ← min-h 44px   │
│                  │ │                          │ │                  │
│                  │ └──────────────────────────┘ │                  │
│                  │                              │                  │
│                  │ 密码                          │  ← label 既有   │
│                  │ ┌────────────────────────┬───┐ │                  │
│                  │ │ ••••••••••••••         │ 👁 │ │  ← 输入区 + 44×44 按钮 │
│                  │ └────────────────────────┴───┘ │    同一行，pr-12 预留  │
│                  │   (输入文本右侧不进入按钮区)      │                  │
│                  │                              │                  │
│                  │ □ 保持登录                     │  ← 既有          │
│                  │ ┌──────────────────────────┐ │                  │
│                  │ │           登录           │ │                  │
│                  │ └──────────────────────────┘ │                  │
│                  └──────────────────────────────┘                  │
│                                                                    │
└────────────────────────────────────────────────────────────────────┘
注：图标为睁眼，按钮可访问名称“显示密码”；点击后变为明文与斜线眼，按钮名称“隐藏密码”，容器宽度与高度不变。
```

#### 窄屏示意（320×568 / 375×812，默认隐藏态）

```text
┌──────────────────────────────┐   ← 320px 视口（375px 时同结构，内容更宽）
│  (左右 px-6 = 24px，内容 272px) │
│                              │
│ 登录                          │
│                              │
│ 邮箱                          │
│ ┌──────────────────────────┐ │
│ │                          │ │
│ └──────────────────────────┘ │
│ 密码                          │
│ ┌──────────────────────┬───┐ │   ← 同一行：文本区约 222px + 44px 按钮
│ │ ••••••••••••         │ 👁 │ │
│ └──────────────────────┴───┘ │
│                              │
│ □ 保持登录                    │
│ ┌──────────────────────────┐ │
│ │           登录           │ │
│ └──────────────────────────┘ │
│ (错误/失效提示在表单内自然换行) │
│                              │
└──────────────────────────────┘
要求：按钮 44×44 CSS px 可点，不覆盖输入文本、不遮挡“保持登录/登录”，
     document.documentElement.scrollWidth <= window.innerWidth。
```

#### 可见态局部示意（显示与隐藏切换）

```text
隐藏态（默认）                              可见态（用户激活后）
 密码                                        密码
┌────────────────────────┬───┐              ┌────────────────────────┬───┐
│ ••••••••••••••         │ 👁 │   ──点击→   │ Synthetic-Only-01      │ 👁‍🗨 │
└────────────────────────┴───┘              └────────────────────────┴───┘
 按钮名称：“显示密码”                          按钮名称：“隐藏密码”
 type="password"                              type="text"（同一 input 元素）
 值保持掩码                                   值逐字符不变；再次激活恢复隐藏态
注：示意图中的明文仅为合成占位，不是任何真实凭据。
```

### D5 组件状态与视觉令牌

仅使用现有 Tailwind 4 类/`globals.css` 令牌，不新增依赖、图标库或外部字体。

| 状态 | 背景 | 图标颜色 | 边框/轮廓 | 光标与说明 |
| --- | --- | --- | --- | --- |
| 默认（隐藏态，睁眼；可见态，斜线眼） | 透明（`transparent`） | `#475569`（slate-600，白底对比约 7.5:1） | 无（位于输入框右侧预留区） | `cursor: pointer`；`touch-action: manipulation`（可加） |
| 悬停（hover，仅精细指针） | `#F1F5F9`（slate-100） | `#0F172A`（slate-900） | 无 | 背景/图标变化，同时保留可访问名称 |
| 按下（active） | `#E2E8F0`（slate-200） | `#0F172A` | 无 | 按下即时反馈 |
| 键盘焦点（focus-visible） | 保持当前背景 | 保持当前图标 | `outline: 2px solid #2563EB; outline-offset: 2px`（对白底约 5.2:1） | 仅键盘可见、不被裁切 |
| 提交中禁用（`disabled` 属性） | 透明（不响应 hover/active） | `#64748B`（slate-500，保持可辨） | 无 | `cursor: not-allowed`；原生 `disabled` 不可聚焦、不可激活；不单靠颜色表达 |
| 可见态图标 | 同各交互状态 | 斜线眼（眼睛带斜杠） | 同左 | 可访问名称「隐藏密码」 |

- 图标为 20×20px 线性 SVG（`stroke-width` 约 1.8–2，`stroke-linecap/linejoin: round`），`stroke="currentColor"`；两种图标几何尺寸一致，切换不引起布局位移。
- 按钮可见背景圆角约 6px（`rounded-r-md`），与输入框右端贴合；不改变输入框既有边框视觉。
- 输入框维持既有样式，仅追加 `min-h-11 w-full pr-12`（邮箱输入追加 `min-h-11` 保持行高一致）；密码文本颜色/字号沿用现有输入样式，不新增“可见态”专属颜色以免暗示安全性变化。
- 不对按钮使用仅图标颜色区分状态；禁用态同时具备 `disabled` 属性与 `cursor`/颜色变化；按钮名称承载动作语义。

### D6 可访问性与键盘规格

- **角色与名称**：`<button type="button">`；隐藏态可访问名称「显示密码」，可见态「隐藏密码」（动态 `aria-label`，并与 `title` 同步；图标 `aria-hidden="true"`、`focusable="false"`）。不使用 `aria-pressed`，避免「显示密码, 已按下」与动态动作名称冲突。
- **关联**：`aria-controls="login-password"` 指向同一密码输入框；输入框保持 `<label htmlFor="login-password">密码</label>` 唯一关联，可访问名称仍为「密码」。
- **不泄露/不重复**：不新增包含密码值的 `aria-live`、`aria-description`、`aria-label` 或隐藏文本；不把明文写入 `title`/错误提示；读屏在输入框上按原生 `text`/`password` 语义朗读值，按钮只播报当前动作。
- **Tab 顺序**：邮箱输入 → 密码输入 → 显示/隐藏密码按钮 → 保持登录复选框 → 登录按钮；提交中按钮 `disabled` 退出 Tab 序且不可激活。
- **键盘行为**：按钮上 Space/Enter 激活切换，不提交表单；输入框内 Enter 维持既有提交行为（提交时复位隐藏）；Tab/Shift+Tab 正常移入移出，无焦点陷阱。
- **可操作尺寸与对比**：触控目标 ≥44×44 CSS px；图标对背景 ≥3:1、焦点环对背景 ≥3:1，满足 WCAG AA 非文本对比；可见状态/禁用状态均有非颜色线索（图标形状变化、`disabled` 语义、可访问名称变化）。
- **定位兼容**：Playwright `getByLabel("密码")` 默认按子串匹配，会同时命中标签为「密码」的输入框与 `aria-label` 含「密码」的按钮；研发阶段须将 `frontend/e2e/login-flow.ts` 的密码输入定位改为精确匹配（如 `page.getByLabel("密码", { exact: true })`）或等价稳定定位，并可回归 `getByRole("button", { name: /显示密码|隐藏密码/ })`。不改产品的可访问名称与既有行为；Testing Library `getByLabelText("密码")` 默认精确匹配，既有 `LoginForm.test.tsx`/`App.test.tsx` 不受影响。

### D7 隐私、安全与状态复位决策

- 仅新增组件内 `passwordVisible` 布尔值；不写 localStorage/sessionStorage/Cookie/IndexedDB/URL，不发往服务端，不 console/日志/遥测/错误上报，不新增字段或接口。
- 不新增读取/复制密码的按钮或文案；明文仅存在于用户主动切换后的同一输入框渲染中，再次隐藏或提交即恢复掩码。
- 切换不触发 `onSubmit`、不运行 `validate()`、不改变 `error`、不调用 `signIn`/任何网络函数；可通过提交回调 spy、MSW 监听与网络请求计数验证。
- 复位点覆盖：初始挂载、提交开始（校验前）、校验失败、登录失败、成功卸载后重入、登出/401 回登录页、刷新、历史前进/后退重挂载；`submitting` 时按钮与输入同被禁用。
- 报告与证据只使用合成密码（如 `Synthetic-Only-01` 一类占位值）或仓库既有 e2e 测试账号；明文态截图使用纯合成值；不把真实账号密码、生产凭据、含凭据的 HAR/日志附入报告或提交材料。

### D8 验证与交接决策

- 组件/路由层沿用 Vitest + Testing Library + MSW，覆盖 D3 全部状态迁移、无请求/无存储/无 console、可访问名称与键盘事件；E2E 沿用 Playwright `html` reporter 生成 `playwright-report/index.html`，覆盖 1280×800、375×812、320×568 的布局、切换、提交复位、失败复位与重入默认隐藏。
- 兼容性人工/真机抽查项（不阻塞 G1）：iOS/Android 软键盘与自动填充在明文/掩码间的表现、真实读屏器播报名称、Windows Edge 原生眼睛是否已被隐藏；若发现偏差按本设计规则修正并复测。
- G1 通过后由研发交付阶段（S2）补齐 `openspec/changes/9cdb0559-login-password-visibility/specs/account-authentication/spec.md` 的增量规格与详细 AC，再实现、测试并向 `release/v0.1.0` 提 PR；G2/G3 人工审批与移卡由编排执行，不代批、不跨卡复用。

## Risks / Trade-offs

| 风险 / 取舍 | 影响 | 缓解 |
| --- | --- | --- |
| 仅图标对少数用户可理解性不足 | 不清楚如何显示密码 | 按钮 `title` 提示 + 动态可访问名称 + 悬停/焦点反馈；验收时验证图标可用性，不足时按方案 2 外置文字按钮作为备选，不改业务规则 |
| 切换按钮误触发表单提交或额外请求 | 违反「切换不提交表单」、可能重复登录 | 原生 `type="button"`、`onClick` 只改状态、无 `form` 属性；测试断言切换后 `onSubmit` 未触发、无 HTTP 请求、无校验提示、输入值不变 |
| 提交/失败/重入后明文残留 | 隐私暴露，SC-08～SC-10 失败 | 提交开始时（校验前）立即复位；失败清空密码沿用既有逻辑并幂等复位；组件卸载重挂载初始 `false`；不持久化；逐路径测试 |
| 拆成两个输入或条件渲染造成值/光标/自动填充丢失 | 既有输入与自动填充回归 | 保持同一受控 input，仅切 `type`；保留 id/name/autoComplete/label/onChange；回归自动填充与既有测试 |
| 窄屏 320px 下输入区被按钮挤压或遮挡文本 | SC-07 遮挡/溢出失败 | 固定 44×44 按钮、输入 `pr-12` 预留、`min-w-0` 不压缩输入、长密码输入框内滚动；Playwright 检查 boundingBox 不重叠与 `scrollWidth <= innerWidth` |
| Playwright `getByLabel("密码")` 子串匹配冲突 | 既有登录 E2E 严格模式报错、回归失败 | `e2e/login-flow.ts` 精确匹配或等价定位（任务 1.4）；保留产品可访问名称；同步跑 Vitest 既有标签定位与全部 E2E |
| 移动端明文态触发自动大写/自动更正/拼写检查 | 显示期间或之后输入被系统改写 | 输入框设置 `autoCapitalize="none"`、`autoCorrect="off"`、`spellCheck={false}`；真机/移动模拟抽查明文输入不被改写 |
| Windows Edge 原生眼睛与应用按钮重复 | 字段右侧出现两个控件、遮挡或语义重复 | `globals.css` 局部 `#login-password::-ms-reveal { display: none; }`；真机/截图抽查，确认自动填充不受影响 |
| 切换时焦点/键盘行为意外 | 键盘用户困惑、回车误提交 | 不拦截原生焦点；按钮上 Enter/Space 只切换；输入框 Enter 仍提交并复位；Tab 顺序与禁用态可验证 |
| 按钮名称含「密码」引起读屏/测试歧义 | 读屏播报或定位冲突 | 动态名称表达当前动作、`aria-controls` 关联输入、图标 `aria-hidden`、不混用 `aria-pressed`；测试辅助精确定位；可访问树检查 |
| 验证材料泄露凭据 | 违反 SC-13 与安全约束 | 组件/E2E 使用合成密码或既有测试账号；明文态截图用合成值；不附真实凭据/HAR；提交前扫描报告与截图内容 |
| 文档与实现、任务追溯漂移 | G1/G2 返工 | 本 `design.md` 与 PRD、`proposal.md`、`tasks.md` 场景编号统一为 SC-01～SC-13；任务逐项列依赖、对应场景与验证方法；实现偏差须同步修订设计与文档并复测 |
| 真实设备能力（软键盘/读屏/浏览器原生图标）无法完全自动化 | 验证覆盖局限 | 列出人工/真机抽查项，E2E 覆盖 Chromium 桌面与窄屏布局，组件测试覆盖语义与状态；未验证项在报告如实标注，不声称已验证 |
