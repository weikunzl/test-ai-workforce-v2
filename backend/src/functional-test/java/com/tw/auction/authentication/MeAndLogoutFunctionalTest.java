package com.tw.auction.authentication;

import com.tw.auction.authentication.account.UserAccount;
import io.restassured.response.Response;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 任务 2.4（L3）：当前用户与登出（design D-6）：me 返回当前账号；登出得 204 并清 Cookie；登出幂等；一处登出不影响另一处。
 */
class MeAndLogoutFunctionalTest extends FunctionalTestBase {

    private static final String UNAUTHENTICATED = "unauthenticated";

    @Test
    void test_returnsCurrentAccount_whenSessionIsValid() {
        UserAccount account = givenAccount("acc@x.com", "阮文A", "Abc12345");
        String token = givenSession(account.getId(), false);

        Response response = getWithSession(ME_PATH, token);

        assertEquals(200, response.statusCode());
        assertEquals(new HashSet<>(Arrays.asList("id", "email", "displayName")),
                response.jsonPath().getMap("$").keySet());
        assertEquals(account.getId(), response.jsonPath().getString("id"));
        assertEquals("acc@x.com", response.jsonPath().getString("email"));
        assertEquals("阮文A", response.jsonPath().getString("displayName"));
    }

    @Test
    void test_returnsOwnAccountForEachSession_whenTwoAccountsAreLoggedIn() {
        UserAccount first = givenAccount("first@x.com", "阮文A", "Abc12345");
        UserAccount second = givenAccount("second@x.com", "阮文B", "Abc12345");
        String firstToken = givenSession(first.getId(), false);
        String secondToken = givenSession(second.getId(), false);

        Response firstMe = getWithSession(ME_PATH, firstToken);
        Response secondMe = getWithSession(ME_PATH, secondToken);

        assertEquals(first.getId(), firstMe.jsonPath().getString("id"));
        assertEquals(second.getId(), secondMe.jsonPath().getString("id"));
    }

    @Test
    void test_returns401Unauthenticated_whenNoSessionIsPresented() {
        Response response = getWithSession(ME_PATH, "not-a-real-token");

        assertEquals(401, response.statusCode());
        assertEquals(UNAUTHENTICATED, response.jsonPath().getString("error_code"));
    }

    @Test
    void test_returns204AndClearsCookie_whenLoggingOut() {
        UserAccount account = givenAccount("acc@x.com", "阮文A", "Abc12345");
        String token = givenSession(account.getId(), true);

        Response response = postWithSession(LOGOUT_PATH, token);

        assertEquals(204, response.statusCode());
        List<String> setCookies = setCookieHeaders(response);
        assertEquals(1, setCookies.size());
        String cookie = setCookies.get(0);
        assertTrue(cookie.startsWith(SESSION_COOKIE_NAME + "="), cookie);
        assertTrue(cookie.contains("Max-Age=0"), cookie);
        assertTrue(cookie.contains("Path=/"), cookie);
        assertTrue(cookie.contains("HttpOnly"), cookie);
        assertTrue(cookie.contains("SameSite=Strict"), cookie);
        assertFalse(sessionRowExists(token));
        assertEquals(0, response.asByteArray().length);
    }

    @Test
    void test_returns401OnMe_whenSessionWasLoggedOut() {
        UserAccount account = givenAccount("acc@x.com", "阮文A", "Abc12345");
        String token = givenSession(account.getId(), false);
        assertEquals(204, postWithSession(LOGOUT_PATH, token).statusCode());

        Response response = getWithSession(ME_PATH, token);

        assertEquals(401, response.statusCode());
        assertEquals(UNAUTHENTICATED, response.jsonPath().getString("error_code"));
    }

    @Test
    void test_keepsOtherSessionOfSameAccount_whenOneSessionLogsOut() {
        UserAccount account = givenAccount("acc@x.com", "阮文A", "Abc12345");
        String browserA = givenSession(account.getId(), false);
        String browserB = givenSession(account.getId(), false);

        assertEquals(204, postWithSession(LOGOUT_PATH, browserA).statusCode());

        assertEquals(401, getWithSession(ME_PATH, browserA).statusCode());
        assertEquals(200, getWithSession(ME_PATH, browserB).statusCode());
        assertTrue(sessionRowExists(browserB));
        assertEquals(1, rowCount("login_session"));
    }

    @Test
    void test_returns204_whenLoggingOutWithoutSession() {
        givenAccount("acc@x.com", "阮文A", "Abc12345");

        Response response = postWithSession(LOGOUT_PATH, "not-a-real-token");

        assertEquals(204, response.statusCode());
        assertEquals(0, rowCount("login_session"));
    }

    @Test
    void test_returns204EveryTime_whenLoggingOutRepeatedly() {
        UserAccount account = givenAccount("acc@x.com", "阮文A", "Abc12345");
        String token = givenSession(account.getId(), false);

        for (int attempt = 1; attempt <= 3; attempt++) {
            Response response = postWithSession(LOGOUT_PATH, token);
            assertEquals(204, response.statusCode(), "第 " + attempt + " 次登出应得 204");
        }
        assertEquals(0, rowCount("login_session"));
    }
}
