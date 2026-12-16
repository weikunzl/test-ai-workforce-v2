package com.tw.auction.authentication.web;

import com.tw.auction.authentication.account.UserAccount;
import lombok.Value;

/** 登录成功与「当前用户」共用的账号视图：{id, email, displayName}（design D-6）。不含密码哈希、不含启用状态。 */
@Value
public class AccountResponse {
    String id;
    String email;
    String displayName;

    public static AccountResponse of(UserAccount account) {
        return new AccountResponse(account.getId(), account.getEmail(), account.getDisplayName());
    }
}
