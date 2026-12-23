# 首页账套本位币

## Purpose

越南财务用户需要在登录后直接确认当前账套的记账币种。一期只有一个账套，首页以越南语显示越南盾标识，沿用现有会话和访问控制，无需用户选择币种。

## ADDED Requirements

### Requirement: 仅在已认证的首页展示本位币

系统 SHALL 在现有认证守卫放行后于首页正文中恰好显示一次可读的 `Đơn vị tiền tệ: VND`，并在离开受保护页面时移除标识。不改变登录、登出和会话有效性判定。

#### Scenario: SC-01 登录后查看首页

- **WHEN** 用户登录成功，进入首页
- **THEN** AC-01 页面正文可见一处完整的越南语标识，保留当前登录人和登出入口
- 测试 `test_restoresCurrencyOnlyAfterLogin_when_userSignsOutAndBackIn`

#### Scenario: SC-02 有效会话刷新

- **WHEN** 用户刷新首页且现有会话检查返回有效用户
- **THEN** AC-02 恢复首页后标识仍然可见且只出现一次
- 测试 `test_showsCurrencyOnce_when_validSessionReloadsHome`

#### Scenario: SC-03 匿名访问

- **WHEN** 未认证用户访问首页或登录页
- **THEN** AC-03 展示登录页，不渲染本位币标识
- 测试 `test_redirectsToLoginAndCallsMeOnce_when_unauthenticatedUserOpensRoot` 和 `test_restoresCurrencyOnlyAfterLogin_when_userSignsOutAndBackIn`

#### Scenario: SC-04 确认会话已失效

- **WHEN** 登录后现有会话机制收到 401 并判定会话失效
- **THEN** AC-04 跳转到登录页并保留原有失效提示，移除本位币标识
- 测试 `test_redirectsToLoginWithExpiredNotice_when_401ArrivesAfterLogin`

#### Scenario: SC-05 登出并再次登录

- **WHEN** 用户成功登出，随后再次登录
- **THEN** AC-05 登出后的登录页没有标识，再次进入首页时恢复一处标识
- 测试 `test_restoresCurrencyOnlyAfterLogin_when_userSignsOutAndBackIn`
