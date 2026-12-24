# Spec Delta：登录页密码显示与隐藏

## Purpose

为使用手机或电脑登录的财务用户，在既有账号密码登录页提供密码输入的临时显示与隐藏切换：默认掩码、切换保留输入且不提交、提交/失败/重入均恢复隐藏，同时保证桌面与窄屏、键盘与读屏可识别，不新增密码持久化、日志或接口。

## ADDED Requirements

### Requirement: 默认隐藏并在同一受控输入中切换

登录页密码输入框 SHALL 默认 `type="password"`，由「密码」标签唯一关联；用户激活内联切换按钮后，同一受控 `<input>` SHALL 在 `password` 与 `text` 之间切换，输入值 MUST 逐字符保留，再次激活恢复掩码；不得复制明文到其他输入框或预览区。（AC-01）

#### Scenario: SC-01 默认掩码进入登录页

- **GIVEN** 用户首次打开登录页或组件重新挂载
- **WHEN** 登录页渲染完成
- **THEN** AC-01 密码输入框为 `type="password"` 且可访问名称为「密码」，切换按钮名称为「显示密码」，页面不出现明文副本或密码恢复入口
- 测试 `test_showsRequiredControls_when_rendered`、`test_rendersPasswordHiddenByDefault_when_loginPageOpens`

#### Scenario: SC-02 切换显示与隐藏保留输入

- **GIVEN** 用户在密码框输入了合成密码
- **WHEN** 用户通过鼠标、触屏或键盘激活切换按钮，随后再次激活
- **THEN** AC-01 首次激活后同一输入框变为 `type="text"` 且值逐字符不变、按钮名称为「隐藏密码」；再次激活恢复 `type="password"` 且值仍不变
- 测试 `test_togglesPasswordVisibility_keepingValueAndNotSubmitting`、`test_switchesWithNativeButtonActivation_keepingFocus_when_buttonFocused`、`test_togglesByTouchAndKeepsLayout_when_mobileEmulation`

### Requirement: 切换不提交表单且无副作用

激活密码显示/隐藏按钮 SHALL NOT 触发表单提交、字段校验、错误提示变化、登录请求或任何网络请求；空值、部分填写、完整填写与已有错误提示状态下行为 MUST 一致；输入框内 Enter 的既有提交行为 SHALL 保持不变。（AC-02）

#### Scenario: SC-03 切换不提交表单且无副作用

- **GIVEN** 表单处于空值、部分填写、完整填写或已有错误提示状态
- **WHEN** 用户激活显示/隐藏按钮
- **THEN** AC-02 不触发表单 `submit`、不运行校验、不改变既有错误提示、不发送任何 HTTP 请求；输入框内 Enter 仍按既有行为提交
- 测试 `test_togglesPasswordVisibility_keepingValueAndNotSubmitting`、`test_doesNotValidateOrRequest_when_togglingWithExistingError`、`test_restoresHiddenAndSendsSingleRequest_when_enterPressedInVisiblePassword`

### Requirement: 键盘可操作与读屏语义

切换按钮 MUST 为原生 `type="button"`，隐藏态可访问名称为「显示密码」、可见态为「隐藏密码」，并 `aria-controls="login-password"`；图标 MUST `aria-hidden="true"` 不被单独朗读，不得新增朗读密码值的区域；Tab 顺序 SHALL 为邮箱→密码→切换按钮→保持登录→登录，Space/Enter 仅切换且焦点留在按钮，提交中按钮禁用不可激活，焦点环可见。（AC-03、AC-04）

#### Scenario: SC-04 键盘可操作与焦点可见

- **GIVEN** 用户仅使用键盘打开登录页
- **WHEN** 用户按 Tab 依次聚焦并用 Space 或 Enter 激活切换按钮
- **THEN** AC-03 Tab 顺序保持邮箱、密码、切换按钮、保持登录、登录；Space/Enter 仅切换可见性且焦点留在按钮；提交中按钮 `disabled` 不可聚焦与激活；焦点环可见且不被裁切
- 测试 `test_switchesWithNativeButtonActivation_keepingFocus_when_buttonFocused`、`test_disablesToggleButton_when_submitting`、`test_movesFocusInExpectedOrder_when_tabbing`、`test_appliesHoverActiveFocusAndDisabledStyles_when_toggling`

#### Scenario: SC-05 读屏可识别当前动作

- **GIVEN** 读屏或可访问性树读取登录页
- **WHEN** 用户查看密码区域与切换按钮
- **THEN** AC-04 隐藏态按钮名称为「显示密码」、可见态为「隐藏密码」且 `aria-controls="login-password"`；图标不被单独朗读，不新增 `aria-live` 区域；密码输入仍以「密码」唯一可定位
- 测试 `test_exposesToggleSemantics_when_passwordHiddenOrVisible`、`test_preservesDefaultHiddenAndTogglesWithoutSubmit_when_desktop`、`test_keeps44pxToggleAndNoOverflow_when_viewport_375x812`、`test_keeps44pxToggleAndNoOverflow_when_viewport_320x568`

### Requirement: 响应式布局与 44×44 触控目标

桌面（1280×800）与窄屏（375×812、320×568）视口下，密码输入框与内联切换按钮 SHALL 位于同一行且互不遮挡；按钮触控目标 MUST 不小于 44×44 CSS px；输入框右侧 SHALL 预留约 48px 文本空间，切换前后输入行宽高 SHALL 不变，无横向滚动与元素重叠。（AC-05）

#### Scenario: SC-06 桌面布局可用

- **GIVEN** 1280×800 桌面视口
- **WHEN** 打开登录页并输入合成密码，切换显示与隐藏
- **THEN** AC-05 标题、邮箱、密码输入与切换按钮、保持登录、登录按钮完整可见；按钮不覆盖输入文本、触控目标 ≥44×44、切换前后无布局位移，悬停/按下/焦点/禁用状态可辨
- 测试 `test_preservesDefaultHiddenAndTogglesWithoutSubmit_when_desktop`、`test_appliesHoverActiveFocusAndDisabledStyles_when_toggling`

#### Scenario: SC-07 窄屏布局可用

- **GIVEN** 375×812 与 320×568 窄屏视口
- **WHEN** 打开登录页并输入合成密码，切换显示与隐藏
- **THEN** AC-05 密码输入与切换按钮同一行互不遮挡、按钮 boundingBox ≥44×44、`document.documentElement.scrollWidth <= window.innerWidth`、错误与会话失效提示自然换行
- 测试 `test_keeps44pxToggleAndNoOverflow_when_viewport_375x812`、`test_keeps44pxToggleAndNoOverflow_when_viewport_320x568`、`test_togglesByTouchAndKeepsLayout_when_mobileEmulation`

### Requirement: 提交触发即恢复隐藏且提交内容不变

点击「登录」或在输入框回车提交时，表单 SHALL 在重复提交保护之后、校验与请求之前立即恢复密码隐藏；校验通过时 MUST 仅发送一次 `POST /api/auth/login`，请求体保持 `{email, password, keepLogin}`；校验失败 SHALL 保留掩码值并只显示既有提示。（AC-06）

#### Scenario: SC-08 提交后恢复隐藏且提交内容不变

- **GIVEN** 密码处于可见状态且已填写合成密码
- **WHEN** 用户点击「登录」或在输入框按 Enter 提交
- **THEN** AC-06 提交开始时密码框恢复 `type="password"` 与按钮名称「显示密码」；校验通过时仅发送一次请求且请求体为原 `{email, password, keepLogin}`；校验失败时保留掩码值并只显示既有校验提示
- 测试 `test_restoresHiddenState_when_submittingVisiblePassword`、`test_restoresHiddenAndSendsSingleRequest_when_enterPressedInVisiblePassword`、`test_keepsMaskedValue_when_validationFailsAfterVisibleSubmit`

### Requirement: 登录失败沿用既有错误与清空逻辑并保持隐藏

登录被拒绝或网络失败时，系统 SHALL 保持既有 `role="alert"` 错误文案与兜底提示，按既有逻辑清空密码、保留邮箱与保持登录，密码 MUST 保持隐藏且按钮恢复「显示密码」可再次操作。（AC-07）

#### Scenario: SC-09 登录失败沿用既有逻辑

- **GIVEN** 用户以可见状态提交了会被拒绝的合成凭据
- **WHEN** 服务端返回 401 文案、无文案兜底或网络失败
- **THEN** AC-07 既有错误文案与 `role="alert"` 不变，密码清空、邮箱与保持登录保留，密码保持隐藏且按钮恢复「显示密码」可操作
- 测试 `test_showsServerMessageAndKeepsEmail_when_loginRejected`、`test_clearsPasswordAndStaysHidden_when_loginRejectedAfterVisibleSubmit`、`test_showsFallbackMessage_when_errorHasNoServerMessage`、`test_restoresHiddenState_when_networkFailsAfterVisibleSubmit`

### Requirement: 再次进入登录页默认隐藏

登录成功跳转后再次回到登录页（登出、会话失效 401、刷新、重新打开或历史前进/后退重新挂载），密码框 SHALL 默认掩码且不残留上次可见状态或值；可见性状态 MUST NOT 持久化。（AC-08）

#### Scenario: SC-10 再次进入默认隐藏

- **GIVEN** 用户曾在可见状态下提交并完成登录，或之后发生登出/会话失效/刷新
- **WHEN** 用户再次进入登录页
- **THEN** AC-08 密码框默认 `type="password"`、值为空、按钮名称为「显示密码」，不残留上次可见状态
- 测试 `test_resetsToHidden_when_formRemountsAfterSuccessfulLogin`、`test_defaultsToHidden_when_reenteringByReloadLogoutOrSessionExpiry`

### Requirement: 自动填充与既有登录流程兼容

密码输入 MUST 保持 `id="login-password"`、`name="password"`、`autoComplete="current-password"` 与既有标签，自动填充值默认隐藏且切换不丢值；既有登录、校验、保持登录、回跳、会话失效、登出与首页流程 MUST 保持；测试定位辅助 SHALL 以精确匹配适配新增按钮名称且不改变产品语义。（AC-09）

#### Scenario: SC-11 自动填充与既有登录流程回归

- **GIVEN** 浏览器自动填充或用户手动输入合成密码，既有登录与会话流程可用
- **WHEN** 用户执行登录、失败、刷新、登出再登录及回跳
- **THEN** AC-09 自动填充属性与值不被切换破坏且默认隐藏；既有组件与 Playwright 登录/会话用例全部通过，无定位冲突回归
- 测试 `test_preservesAutofillAttributesAndValue_when_toggling`、`test_callsLoginWithEnteredCredentials_when_submitted`、`test_showsAccountNameOnHomePage_when_loggingInWithInitializedAccount`、`test_keepsCredentialsOutOfPageScripts_when_loggedIn`、`test_togglesByTouchAndKeepsLayout_when_mobileEmulation`

### Requirement: 无新增持久化、日志或接口

显示/隐藏切换 SHALL NOT 发起 HTTP 请求或读写 localStorage、sessionStorage、Cookie、IndexedDB 与 URL；系统 MUST NOT 新增密码或可见性日志、console、遥测、接口、服务端字段或依赖；认证 API、AuthContext、`http.ts` 与路由守卫 SHALL 保持不变。（AC-10）

#### Scenario: SC-12 无新增持久化、日志或接口

- **GIVEN** 用户在登录页多次切换密码可见性
- **WHEN** 检查网络、浏览器存储、URL、源码与依赖差异
- **THEN** AC-10 切换期间请求数为 0，存储与 URL 不含密码或可见性状态，无新增 console/日志/遥测/接口/依赖，认证契约与状态机未改动
- 测试 `test_writesNoStorageOrUrlAndLogsNothing_when_toggling`、`test_makesNoRequest_when_togglingVisibility`、`test_togglesByTouchAndKeepsLayout_when_mobileEmulation`

### Requirement: 验证材料仅含合成凭据

测试、截图、HTML 自测报告与提交材料 SHALL 仅使用合成密码或仓库既有 e2e 测试账号，不得包含真实凭据或生产账号密码；明文态截图 MUST 使用纯合成值。（AC-11）

#### Scenario: SC-13 验证材料不含真实凭据

- **GIVEN** 组件测试、Playwright 用例与自测报告产物
- **WHEN** 审查用例输入、截图与报告文本
- **THEN** AC-11 明文态仅出现合成占位值或仓库既有 e2e 测试账号，报告与附件不包含真实凭据或生产账号密码
- 测试 `test_preservesDefaultHiddenAndTogglesWithoutSubmit_when_desktop`、`test_keeps44pxToggleAndNoOverflow_when_viewport_375x812`、`test_keeps44pxToggleAndNoOverflow_when_viewport_320x568`、`test_togglesByTouchAndKeepsLayout_when_mobileEmulation`

<!-- 追溯：AC-01～AC-11 对应 PRD SC-01～SC-13；tasks.md 1.1、1.2、1.3、1.4、2.1、2.2、2.3、3.1、3.2、3.3、3.4、4.1、4.2、4.3；设计 D1～D8。 -->
