# Spec Delta：首页越南盾金额格式化预览

## Purpose

为已登录的越南财务用户提供首页本地越南盾金额格式化预览：实时分组显示、严格输入校验、一键清空与复制、桌面与手机端可用，且不产生交易、存储或网络副作用。

## ADDED Requirements

### Requirement: 首页内嵌入口与会话边界
**AC-01** 已登录用户进入 `/` 时，首页 SHALL 在现有首页壳内渲染独立的越南盾金额格式化预览模块（标题、带标签输入框、预览区、清空与复制按钮），并 MUST 保持既有标题、登录人、登出按钮、`Đơn vị tiền tệ: VND` 与占位文案不变、不出现脚手架关键词。**AC-02** 未认证或会话失效访问 `/` 时 MUST 不渲染该模块并沿用既有守卫跳转 `/login`；登录成功后回到首页 SHALL 显示初始空状态模块；登出后模块 MUST 卸载，重新登录、刷新或重新挂载后 MUST 回到初始空状态。

#### Scenario: SC-01 登录后首页入口
- **GIVEN** 用户已登录并进入 `/` 首页
- **WHEN** 首页渲染完成
- **THEN** AC-01 页面在既有首页壳内显示模块标题、金额输入框标签、预览区、清空与复制按钮，且既有标题、登录人、登出按钮、`Đơn vị tiền tệ: VND` 与占位文案保持可见不变，页面不出现脚手架关键词
- 测试 `test_rendersVndAmountPreviewWithExistingShell`、`test_keepsExistingShellCopyAndNoScaffoldKeywords`、`test_formatsAmountAndUpdatesPreview_whenTyping`
<!-- 验收场景　入口与会话边界 -->
<!-- 追溯：AC-01（FR-01） / tasks.md 1.1、6.2 / SC-01。 -->

#### Scenario: SC-02 未认证不展示且登录后为空状态
- **GIVEN** 用户未登录或会话已失效
- **WHEN** 用户访问 `/`，随后完成登录回到 `/`
- **THEN** AC-02 未认证时模块控件不渲染并按既有守卫跳转 `/login`；登录成功后回到 `/` 可见处于空状态的金额预览模块
- 测试 `test_doesNotRenderAmountPreview_whenUnauthenticated`、`test_showsEmptyAmountPreview_whenLoggedIn`
<!-- 验收场景　入口与会话边界 -->
<!-- 追溯：AC-01、AC-02（FR-01） / tasks.md 1.2、6.2 / SC-02。 -->

#### Scenario: SC-03 登出、刷新与重新登录后状态复位
- **GIVEN** 用户已在首页输入金额并使用过预览或复制
- **WHEN** 用户登出，随后重新登录或刷新首页
- **THEN** AC-02 登出后登录页无模块控件；重新登录或刷新后输入、预览、错误与复制反馈均为初始空状态
- 测试 `test_resetsAmountPreview_whenSigningOutAndBackIn`、`test_resetsAmountPreview_whenHomeRemounts`、`test_resetsAfterLogoutAndRelogin`
<!-- 验收场景　入口与会话边界 -->
<!-- 追溯：AC-01、AC-02（FR-01） / tasks.md 1.3、6.2 / SC-03。 -->

### Requirement: 确定性格式化与实时预览
**AC-03** 系统 SHALL 对合法非负整数输入仅以字符串处理：去掉多余前导零后，从右向左每 3 位插入 `.`（U+002E），末尾追加单个普通空格（U+0020）与 `₫`（U+20AB）；输出 MUST 与浏览器区域设置无关，且不得使用 `Intl.NumberFormat`、`Number` 或 `parseInt` 转换金额。**AC-04** 输入内容每次变化时 SHALL 立即同步更新预览、错误提示与按钮状态，不等待失焦、提交或防抖。**AC-05** 前导零 MUST 归一（`000123`→`123 ₫`、`000`→`0 ₫`、`0001000`→`1.000 ₫`），任意长度数字 MUST 完整分组且不丢位、不科学计数。**AC-06** 输入为空（含逐字符删空）时预览 SHALL 显示空态引导占位、不显示 `₫` 金额结果，复制按钮 MUST 禁用。

#### Scenario: SC-04 示例金额实时格式化
- **GIVEN** 已登录用户位于 `/` 首页且模块处于空状态
- **WHEN** 用户在输入框输入 `1234567`，无需提交或失焦
- **THEN** AC-03、AC-04 预览区实时显示 `1.234.567 ₫`，清空与复制按钮均可用
- 测试 `test_formatsExampleAndGroupBoundaries`、`test_updatesPreviewImmediately_whenInputChanges`
<!-- 验收场景　金额格式化与实时预览 -->
<!-- 追溯：AC-03、AC-04（FR-02、FR-03） / tasks.md 2.1 / SC-04。 -->

#### Scenario: SC-05 变化同步与分组边界
- **GIVEN** 模块已处于有效输入状态
- **WHEN** 用户追加、删除或替换任意数字字符
- **THEN** AC-03、AC-04 预览同步更新；`0`→`0 ₫`、`999`→`999 ₫`、`1000`→`1.000 ₫`、`123456`→`123.456 ₫`、`12345678`→`12.345.678 ₫`
- 测试 `test_formatsExampleAndGroupBoundaries`、`test_updatesPreviewImmediately_whenInputChanges`
<!-- 验收场景　金额格式化与实时预览 -->
<!-- 追溯：AC-03、AC-04（FR-02、FR-03） / tasks.md 2.1 / SC-05。 -->

#### Scenario: SC-06 前导零归一
- **GIVEN** 模块处于空状态或已输入其他数字
- **WHEN** 用户输入 `000123`、`000` 或 `0001000`
- **THEN** AC-05 预览分别显示 `123 ₫`、`0 ₫`、`1.000 ₫`，输入框保留用户原始输入
- 测试 `test_normalizesLeadingZeros`、`test_normalizesLeadingZerosInPreview`
<!-- 验收场景　金额格式化与实时预览 -->
<!-- 追溯：AC-05（FR-02、R-04） / tasks.md 2.2 / SC-06。 -->

#### Scenario: SC-07 超长数字不丢精度
- **GIVEN** 模块处于空状态
- **WHEN** 用户输入 30 位数字 `123456789012345678901234567890` 或 `9007199254740993`
- **THEN** AC-05 预览完整显示 `123.456.789.012.345.678.901.234.567.890 ₫` 与 `9.007.199.254.740.993 ₫`，无科学计数、无四舍五入或精度丢失
- 测试 `test_keepsPrecisionForVeryLongDigits`、`test_keepsVeryLongAmountFullyVisibleInPreview`
<!-- 验收场景　金额格式化与实时预览 -->
<!-- 追溯：AC-05（R-05） / tasks.md 2.3 / SC-07。 -->

#### Scenario: SC-08 退格至空恢复空态
- **GIVEN** 输入框中有合法金额并已显示格式化预览
- **WHEN** 用户用退格把输入删空
- **THEN** AC-06 预览恢复空态引导占位，不显示 `₫` 金额结果，复制按钮禁用
- 测试 `test_restoresEmptyState_whenInputDeletedToEmpty`、`test_disablesClearAndCopy_whenEmpty`
<!-- 验收场景　金额格式化与实时预览 -->
<!-- 追溯：AC-06（R-09） / tasks.md 2.4 / SC-08。 -->

### Requirement: 严格输入校验与错误提示
**AC-07** 系统 SHALL 按固定优先级把每次输入归为唯一状态：空 → 首字符为 `-`（U+002D）或 `−`（U+2212）的负数 → 仅含 `0-9` 与 `.`/`,` 且含分隔符的小数/分隔符 → 含 `0-9` 之外字符的非法字符 → 合法非负整数；MUST NOT 改写、裁剪或清洗用户输入。**AC-08** 错误状态下页面 SHALL 仅显示对应当前分类的一条越南语提示（负数、小数/分隔符或非法字符），提示节点 MUST 为 `role="alert"`，输入框 MUST `aria-invalid="true"` 且经 `aria-describedby` 关联提示；预览 MUST 显示中性占位且不保留旧结果，复制 MUST 禁用。**AC-09** 错误输入修正为合法数字后，错误提示 SHALL 立即消失、预览与复制可用状态 MUST 立即恢复；改为空输入则回到空状态。

#### Scenario: SC-12 负数错误
- **GIVEN** 模块处于空状态或有效输入状态
- **WHEN** 用户输入 `-123`、`-0` 或 `−100`
- **THEN** AC-07、AC-08 仅显示负数提示 `Số tiền không được là số âm. Vui lòng nhập số nguyên không âm.`，预览不显示格式化结果，复制禁用且输入未被改写
- 测试 `test_classifiesNegativeInputs`、`test_showsNegativeMessage_whenInputIsNegative`
<!-- 验收场景　输入校验与错误提示 -->
<!-- 追溯：AC-07、AC-08（R-03、R-10、R-13） / tasks.md 4.1、4.3 / SC-12。 -->

#### Scenario: SC-13 小数与分隔符错误
- **GIVEN** 模块处于空状态或有效输入状态
- **WHEN** 用户输入 `12,5`、`0,5`、`1.234` 或 `12.`
- **THEN** AC-07、AC-08 仅显示小数/分隔符提示 `Chỉ hỗ trợ số nguyên VND. Vui lòng không nhập dấu thập phân hoặc dấu phân cách.`，预览不显示格式化结果，复制禁用，且 `12,5` 不被改写为 `125` 或 `12`
- 测试 `test_classifiesDecimalAndSeparatorInputs`、`test_showsDecimalMessage_whenInputHasDecimalOrSeparator`
<!-- 验收场景　输入校验与错误提示 -->
<!-- 追溯：AC-07、AC-08（R-11） / tasks.md 4.1、4.3 / SC-13。 -->

#### Scenario: SC-14 非法字符错误
- **GIVEN** 模块处于空状态或有效输入状态
- **WHEN** 用户输入 `12a`、`1 000`、`100₫`、`１２３`、`+100` 或 ` 123`
- **THEN** AC-07、AC-08 仅显示非法字符提示 `Chỉ được nhập chữ số 0-9. Vui lòng xóa các ký tự không hợp lệ.`，预览不显示格式化结果，复制禁用，输入保持原样
- 测试 `test_classifiesIllegalCharacters`、`test_showsIllegalMessage_whenInputHasIllegalCharacters`
<!-- 验收场景　输入校验与错误提示 -->
<!-- 追溯：AC-07、AC-08（R-01、R-02、R-12） / tasks.md 4.1、4.3 / SC-14。 -->

#### Scenario: SC-15 混合输入判定优先级
- **GIVEN** 模块处于空状态
- **WHEN** 用户分别输入 `-12,5`、`1.2a`、`--1`
- **THEN** AC-07 `-12,5` 与 `--1` 显示负数提示，`1.2a` 显示非法字符提示；每次只显示一条与当前输入对应的错误提示
- 测试 `test_appliesPriorityToMixedInputs`、`test_showsOnlyHighestPriorityMessage_whenInputIsMixed`
<!-- 验收场景　输入校验与错误提示 -->
<!-- 追溯：AC-07（R-03） / tasks.md 4.1 / SC-15。 -->

#### Scenario: SC-16 错误恢复且不残留旧结果
- **GIVEN** 用户已输入 `123` 并看到 `123 ₫`
- **WHEN** 用户把输入改为 `123a`，随后再改为 `1234`
- **THEN** AC-08、AC-09 输入 `123a` 后预览不再显示 `123 ₫`、显示中性占位与非法字符提示且复制禁用；改为 `1234` 后错误立即消失并显示 `1.234 ₫`、复制恢复可用
- 测试 `test_hidesPreviousResultAndRecoversImmediately_whenInputFixed`、`test_associatesErrorWithInputForScreenReaders`
<!-- 验收场景　输入校验与错误提示 -->
<!-- 追溯：AC-08、AC-09（R-09、R-13、R-14） / tasks.md 4.2、4.3 / SC-16。 -->

### Requirement: 一键清空与复制反馈
**AC-10** 清空按钮 SHALL 在输入非空（含错误态）时可用、空态时禁用；点击后 MUST 同时清空输入、预览、错误提示与复制反馈，恢复初始空状态，禁用清空与复制，并将焦点移回输入框。**AC-11** 复制按钮 SHALL 仅在合法整数且存在格式化结果时可用；点击后 MUST 将预览文本逐字符（含 `.`、单个空格、`₫`）写入剪贴板，不改变输入与预览，并显示可播报的成功反馈「Đã sao chép」约 2 秒后消失；输入变化或清空 MUST 提前清除反馈与定时器。**AC-12** 空态与错误态复制按钮 MUST 禁用且不调用剪贴板；剪贴板缺失或写入被拒绝时 SHALL 显示友好失败提示「Không thể sao chép. Vui lòng chọn và sao chép thủ công.」，保持预览不变、页面不崩溃且文本可手动选择。

#### Scenario: SC-09 一键清空
- **GIVEN** 模块处于有效状态或错误状态
- **WHEN** 用户点击清空按钮
- **THEN** AC-10 输入框、预览、错误提示与复制反馈同时清除并恢复初始空状态，清空与复制按钮禁用，焦点回到输入框；空状态时清空按钮本身禁用
- 测试 `test_clearsInputPreviewAndFeedback_andFocusesInput_whenClearClicked`、`test_clearsErrorStateAndFocusesInput_whenClearClickedInErrorState`、`test_disablesClearAndCopy_whenEmpty`
<!-- 验收场景　清空与复制 -->
<!-- 追溯：AC-10（R-15） / tasks.md 3.1 / SC-09。 -->

#### Scenario: SC-10 复制成功与短暂反馈
- **GIVEN** 输入框为合法金额并显示 `1.234.567 ₫`
- **WHEN** 用户点击复制按钮并成功写入剪贴板
- **THEN** AC-11 剪贴板写入与预览逐字符一致的内容，输入与预览不变，出现可播报的成功反馈「Đã sao chép」并在约 2 秒后自动消失；新输入或清空提前清除反馈
- 测试 `test_writesExactPreviewTextAndShowsTemporarySuccessFeedback`、`test_clearsCopyFeedbackEarly_whenInputChangesOrCleared`、`test_clearsAndCopiesFormattedAmount`
<!-- 验收场景　清空与复制 -->
<!-- 追溯：AC-11（R-16、R-17、R-18） / tasks.md 3.2 / SC-10。 -->

#### Scenario: SC-11 复制禁用与失败提示
- **GIVEN** 模块处于空状态、错误状态，或剪贴板不可用/写入被拒绝
- **WHEN** 用户查看或点击复制按钮
- **THEN** AC-12 空态与错误态复制按钮禁用且不调用剪贴板；不可用或拒绝时显示友好失败提示，预览不变、页面不崩溃且预览文本可手动选择
- 测试 `test_disablesCopyAndSkipsClipboard_whenErrorState`、`test_showsFriendlyFailure_whenClipboardWriteRejects`、`test_showsFriendlyFailure_whenClipboardUnavailable`
<!-- 验收场景　清空与复制 -->
<!-- 追溯：AC-12（R-16、R-19） / tasks.md 3.3 / SC-11。 -->

### Requirement: 响应式布局、视觉一致与无障碍
**AC-13** 模块 SHALL 沿用首页视觉语言（白底卡片、`rounded-lg`、`border-slate-200`、`slate` 文字与蓝色主操作），在 1280×800 桌面视口 MUST 无重叠、无截断、无横向滚动。**AC-14** 在 375×667 与 320×568 手机视口 SHALL 单列完整展示且 `document.documentElement.scrollWidth <= clientWidth`；输入框与清空、复制按钮 MUST 有不小于 44×44px 的触控目标；超长金额预览 MUST 自动换行完整可读，清空与复制定位可用。**AC-15** 键盘 Tab 顺序 SHALL 为输入框 → 清空 → 复制；输入框 MUST 有可见且关联的标签与可见焦点样式；复制成功/失败反馈 MUST 位于 `aria-live="polite"` 区域；禁用按钮 MUST 为原生 `disabled` 可识别。

#### Scenario: SC-17 桌面端布局与风格
- **GIVEN** 视口为 1280×800 且用户已登录进入首页
- **WHEN** 用户查看金额预览模块并输入金额
- **THEN** AC-13 模块与首页现有白底卡片风格一致，输入、清空、预览与复制互不重叠或截断，`document.documentElement.scrollWidth <= clientWidth`
- 测试 `test_appliesResponsiveTouchAndWrapClasses_whenRendered`、`test_keepsDesktopLayout_when_1280x800`
<!-- 验收场景　响应式布局与无障碍 -->
<!-- 追溯：AC-13（R-20、R-21） / tasks.md 5.1 / SC-17。 -->

#### Scenario: SC-18 手机端单列与触控目标
- **GIVEN** 视口为 375×667 或 320×568 且用户已登录进入首页
- **WHEN** 用户输入 30 位长金额并操作清空与复制
- **THEN** AC-14 模块单列完整展示、无横向滚动，输入框与按钮边界不小于 44×44px，长金额换行完整可见，核心操作可正常使用
- 测试 `test_appliesResponsiveTouchAndWrapClasses_whenRendered`、`test_keepsMobileLayoutAnd44pxTargets_when_375x667_and_320x568`
<!-- 验收场景　响应式布局与无障碍 -->
<!-- 追溯：AC-14（R-22） / tasks.md 5.2 / SC-18。 -->

#### Scenario: SC-19 键盘顺序与读屏语义
- **GIVEN** 用户仅使用键盘或读屏软件访问首页金额预览模块
- **WHEN** 用户按 Tab 依次移动焦点、输入金额、触发错误并点击清空或复制
- **THEN** AC-15 Tab 顺序为输入框 → 清空 → 复制；输入框有可见关联标签与可见焦点样式；错误提示与反馈可被读屏播报；清空后焦点回到输入框；禁用按钮为原生 `disabled` 可识别
- 测试 `test_keepsKeyboardOrderAndLiveFeedbackSemantics`、`test_associatesErrorWithInputForScreenReaders`、`test_followsKeyboardOrderAndReturnsFocus_whenClearing`
<!-- 验收场景　响应式布局与无障碍 -->
<!-- 追溯：AC-15（R-13、R-18、R-23） / tasks.md 5.3 / SC-19。 -->

### Requirement: 本地预览无副作用与既有回归
**AC-16** 模块 SHALL 仅使用组件内存状态，任何交互 MUST NOT 发起 HTTP/WS 请求，不读写 `localStorage`、`sessionStorage`、IndexedDB 或 Cookie，不调用交易、保存或汇率换算能力；刷新、重新挂载或重新登录后 MUST 回到空状态；既有登录、会话、首页与路由守卫行为及测试 MUST 保持通过，不新增依赖或后端改动。

#### Scenario: SC-20 本地预览无副作用
- **GIVEN** 模块可在已登录首页使用
- **WHEN** 用户完成输入、改错、清空与复制全过程，并刷新或重新挂载页面
- **THEN** AC-16 全过程不发起 HTTP/WS 请求、不读写任何持久化存储与 Cookie；刷新或重新挂载后回到空状态；既有登录、会话、首页与路由守卫回归测试及构建保持通过
- 测试 `test_doesNotTouchNetworkOrStorage_duringInteractions`、`test_resetsToEmpty_whenRemounted`、`test_makesNoExtraRequestsOrStorage_whenPreviewing`
<!-- 验收场景　无副作用与范围 -->
<!-- 追溯：AC-16（R-24、R-25、R-26） / tasks.md 6.1、6.2 / SC-20。 -->
