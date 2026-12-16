package com.tw.auction.authentication;

import com.tw.auction.authentication.account.UserAccount;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * G2 第 7 条同类缺陷（L1）：{@link LoginResult} 的字符串表示不能带出会话令牌原文。
 * 类是 Lombok {@code @Value}，默认的 {@code toString()} 会把 token 拼进去。
 */
class LoginResultTest {

    private static final String TOKEN = "raw-session-token-0123456789";

    @Test
    void test_keepsRawTokenOutOfToString_whenLoginSucceeds() {
        // Arrange
        UserAccount account = UserAccount.register("id-1", "acc@x.com", "阮文A", "hash", false, Instant.EPOCH);
        LoginResult result = new LoginResult(account, TOKEN);

        // Act
        String rendered = result.toString();

        // Assert：令牌确实在对象里，但不在字符串表示里
        assertEquals(TOKEN, result.getToken());
        assertFalse(rendered.contains(TOKEN), "toString() must not contain the raw session token");
    }
}
