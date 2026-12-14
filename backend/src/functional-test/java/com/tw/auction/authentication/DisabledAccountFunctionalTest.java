package com.tw.auction.authentication;

import com.tw.auction.authentication.account.UserAccount;
import io.restassured.response.Response;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 任务 2.6（L3）：停用账号对已有会话的影响（design D-7）：停用不改变已有登录状态，到期时间照旧；重新登录被拒。
 */
class DisabledAccountFunctionalTest extends FunctionalTestBase {

    private static final String EMAIL = "acc@x.com";

    private static final String PASSWORD = "Abc12345";

    @Test
    void test_keepsExistingSession_whenAccountIsDisabled() {
        UserAccount account = givenAccount(EMAIL, "阮文A", PASSWORD);
        String token = sessionTokenOf(login(EMAIL, PASSWORD, false));

        disable(account);
        advance(Duration.ofMinutes(10));
        Response response = getWithSession(ME_PATH, token);

        assertEquals(200, response.statusCode());
        assertEquals(account.getId(), response.jsonPath().getString("id"));
    }

    @Test
    void test_rejectsReloginButKeepsCurrentSession_whenAccountIsDisabled() {
        UserAccount account = givenAccount(EMAIL, "阮文A", PASSWORD);
        String token = sessionTokenOf(login(EMAIL, PASSWORD, false));

        disable(account);
        Response relogin = loginWithSession(EMAIL, PASSWORD, false, token);

        assertEquals(401, relogin.statusCode());
        assertEquals("invalid_credentials", relogin.jsonPath().getString("error_code"));
        assertEquals("邮箱或密码错误", relogin.jsonPath().getString("message"));
        assertTrue(setCookieHeaders(relogin).isEmpty(), "登录被拒不能动现有 Cookie");
        assertTrue(sessionRowExists(token), "登录被拒不能吊销现有会话");
        assertEquals(200, getWithSession(ME_PATH, token).statusCode());
    }

    @Test
    void test_expiresOnIdleTimeoutAfterDisabling_whenIdleFor31Minutes() {
        UserAccount account = givenAccount(EMAIL, "阮文A", PASSWORD);
        String token = sessionTokenOf(login(EMAIL, PASSWORD, false));

        disable(account);
        advance(Duration.ofMinutes(10));
        assertEquals(200, getWithSession(ME_PATH, token).statusCode());

        advance(Duration.ofMinutes(31));
        assertEquals(401, getWithSession(ME_PATH, token).statusCode(), "停用不改变到期时间，空闲 31 分钟照样失效");
        assertFalse(sessionRowExists(token));
    }

    /** 夹具：直接改库，模拟管理侧停用账号；没有停用账号的接口。 */
    private void disable(UserAccount account) {
        jdbcTemplate.update("UPDATE user_account SET enabled = false WHERE id = ?", account.getId());
    }
}
