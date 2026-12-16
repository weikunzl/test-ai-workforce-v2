package com.tw.auction.authentication;

import com.tw.auction.authentication.account.UserAccount;
import lombok.ToString;
import lombok.Value;

/** 登录成功的产物：账号信息与刚建立的会话令牌（原文只在这里出现一次，由接口层写进 Cookie，不参与 toString）。 */
@Value
public class LoginResult {
    UserAccount account;
    @ToString.Exclude
    String token;
}
