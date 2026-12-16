package com.tw.auction.authentication;

import com.tw.auction.authentication.account.UserAccount;
import io.restassured.response.Response;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 任务 2.3（L3）：登录接口契约（design D-6）与 Cookie 属性（design D-8）。
 */
class LoginFunctionalTest extends FunctionalTestBase {

    private static final String EMAIL = "acc@x.com";

    private static final String PASSWORD = "Abc12345";

    private static final String DISPLAY_NAME = "阮文A";

    private static final String INVALID_CREDENTIALS = "invalid_credentials";

    private static final String INVALID_PARAMETER = "invalid_parameter";

    private static final String WRONG_PASSWORD_MESSAGE = "邮箱或密码错误";

    @Test
    void test_returnsAccountInBody_whenLoginSucceeds() {
        UserAccount account = givenAccount(EMAIL, DISPLAY_NAME, PASSWORD);

        Response response = login(EMAIL, PASSWORD, false);

        assertEquals(200, response.statusCode());
        assertEquals(new HashSet<>(Arrays.asList("id", "email", "displayName")),
                response.jsonPath().getMap("$").keySet());
        assertEquals(account.getId(), response.jsonPath().getString("id"));
        assertEquals(EMAIL, response.jsonPath().getString("email"));
        assertEquals(DISPLAY_NAME, response.jsonPath().getString("displayName"));
    }

    @Test
    void test_ignoresEmailCaseAndSurroundingWhitespace_whenLoggingIn() {
        givenAccount(EMAIL, DISPLAY_NAME, PASSWORD);

        Response response = login("  ACC@X.COM ", PASSWORD, false);

        assertEquals(200, response.statusCode());
        assertEquals(EMAIL, response.jsonPath().getString("email"));
    }

    @Test
    void test_setsPersistentCookie_whenKeepLoginIsTrue() {
        givenAccount(EMAIL, DISPLAY_NAME, PASSWORD);

        List<String> setCookies = setCookieHeaders(login(EMAIL, PASSWORD, true));

        assertEquals(1, setCookies.size());
        String cookie = setCookies.get(0);
        assertTrue(cookie.startsWith(SESSION_COOKIE_NAME + "="), cookie);
        assertTrue(cookie.contains("Path=/"), cookie);
        assertTrue(cookie.contains("Max-Age=2592000"), cookie);
        assertTrue(cookie.contains("HttpOnly"), cookie);
        assertTrue(cookie.contains("SameSite=Strict"), cookie);
        assertFalse(cookie.contains("Domain="), cookie);
    }

    @Test
    void test_setsSessionCookieWithoutExpiry_whenKeepLoginIsFalse() {
        givenAccount(EMAIL, DISPLAY_NAME, PASSWORD);

        List<String> setCookies = setCookieHeaders(login(EMAIL, PASSWORD, false));

        assertEquals(1, setCookies.size());
        String cookie = setCookies.get(0);
        assertTrue(cookie.startsWith(SESSION_COOKIE_NAME + "="), cookie);
        assertTrue(cookie.contains("Path=/"), cookie);
        assertTrue(cookie.contains("HttpOnly"), cookie);
        assertTrue(cookie.contains("SameSite=Strict"), cookie);
        assertFalse(cookie.contains("Max-Age"), cookie);
        assertFalse(cookie.contains("Expires"), cookie);
    }

    @Test
    void test_setsNoCookie_whenLoginFails() {
        givenAccount(EMAIL, DISPLAY_NAME, PASSWORD);

        Response response = login(EMAIL, "Wrong1234", false);

        assertEquals(401, response.statusCode());
        assertTrue(setCookieHeaders(response).isEmpty());
    }

    @Test
    void test_returnsIdenticalBodies_whenEmailUnknownPasswordWrongOrAccountDisabled() {
        givenAccount(EMAIL, DISPLAY_NAME, PASSWORD);
        givenDisabledAccount("gone@x.com", "阮文B", "Gone12345");

        Response wrongPassword = login(EMAIL, "Wrong1234", false);
        Response unknownEmail = login("nobody@x.com", PASSWORD, false);
        Response disabledAccount = login("gone@x.com", "Gone12345", false);

        assertEquals(401, wrongPassword.statusCode());
        assertEquals(401, unknownEmail.statusCode());
        assertEquals(401, disabledAccount.statusCode());
        assertArrayEquals(wrongPassword.asByteArray(), unknownEmail.asByteArray());
        assertArrayEquals(wrongPassword.asByteArray(), disabledAccount.asByteArray());
        assertEquals(INVALID_CREDENTIALS, wrongPassword.jsonPath().getString("error_code"));
        assertEquals(WRONG_PASSWORD_MESSAGE, wrongPassword.jsonPath().getString("message"));
    }

    @Test
    void test_succeedsOnEleventhAttempt_whenTenWrongPasswordsWereRejected() {
        givenAccount(EMAIL, DISPLAY_NAME, PASSWORD);

        for (int attempt = 1; attempt <= 10; attempt++) {
            Response rejected = login(EMAIL, "Wrong1234", false);
            assertEquals(401, rejected.statusCode(), "第 " + attempt + " 次错误密码应被拒绝");
        }

        Response accepted = login(EMAIL, PASSWORD, false);

        assertEquals(200, accepted.statusCode());
    }

    @Test
    void test_rejectsWithUnifiedMessage_whenPasswordBreaksCompositionRule() {
        givenAccount(EMAIL, DISPLAY_NAME, PASSWORD);

        Response response = login(EMAIL, "abc", false);

        assertEquals(401, response.statusCode());
        assertEquals(INVALID_CREDENTIALS, response.jsonPath().getString("error_code"));
        assertEquals(WRONG_PASSWORD_MESSAGE, response.jsonPath().getString("message"));
    }

    @Test
    void test_returns400InvalidParameter_whenPasswordFieldIsMissing() {
        givenAccount(EMAIL, DISPLAY_NAME, PASSWORD);

        Response response = given().contentType("application/json")
                .body("{\"email\":\"" + EMAIL + "\"}")
                .when().post(LOGIN_PATH);

        assertEquals(400, response.statusCode());
        assertEquals(INVALID_PARAMETER, response.jsonPath().getString("error_code"));
    }

    @Test
    void test_returns400InvalidParameter_whenPasswordFieldIsBlank() {
        givenAccount(EMAIL, DISPLAY_NAME, PASSWORD);

        Response response = given().contentType("application/json")
                .body("{\"email\":\"" + EMAIL + "\",\"password\":\"   \"}")
                .when().post(LOGIN_PATH);

        assertEquals(400, response.statusCode());
        assertEquals(INVALID_PARAMETER, response.jsonPath().getString("error_code"));
    }

    @Test
    void test_returns400InvalidParameter_whenBodyIsNotJson() {
        givenAccount(EMAIL, DISPLAY_NAME, PASSWORD);

        Response response = given().contentType("application/json")
                .body("not json at all")
                .when().post(LOGIN_PATH);

        assertEquals(400, response.statusCode());
        assertEquals(INVALID_PARAMETER, response.jsonPath().getString("error_code"));
    }

    @Test
    void test_returns400InvalidParameter_whenPasswordIsTooLong() {
        givenAccount(EMAIL, DISPLAY_NAME, PASSWORD);
        String tooLongPassword = repeat('A', 32) + repeat('1', 33);

        Response response = login(EMAIL, tooLongPassword, false);

        assertEquals(400, response.statusCode());
        assertEquals(INVALID_PARAMETER, response.jsonPath().getString("error_code"));
    }

    @Test
    void test_returns400InvalidParameter_whenRequestIsFormEncoded() {
        givenAccount(EMAIL, DISPLAY_NAME, PASSWORD);

        Response response = given().contentType("application/x-www-form-urlencoded")
                .formParam("email", EMAIL).formParam("password", PASSWORD)
                .when().post(LOGIN_PATH);

        assertEquals(400, response.statusCode());
        assertEquals(INVALID_PARAMETER, response.jsonPath().getString("error_code"));
    }

    @Test
    void test_revokesOldSession_whenLoggedInUserLogsInAgain() {
        givenAccount(EMAIL, DISPLAY_NAME, PASSWORD);
        String oldToken = sessionTokenOf(login(EMAIL, PASSWORD, false));

        Response secondLogin = loginWithSession(EMAIL, PASSWORD, false, oldToken);

        assertEquals(200, secondLogin.statusCode());
        String newToken = sessionTokenOf(secondLogin);
        assertFalse(newToken.equals(oldToken));
        assertFalse(sessionRowExists(oldToken));
        assertEquals(401, getWithSession(ME_PATH, oldToken).statusCode());
        assertTrue(sessionRowExists(newToken));
        assertTrue(sessionService.authenticate(newToken).isPresent(), "新会话应可被认证");
    }

    @Test
    void test_hasNoWwwAuthenticateHeader_whenLoginIsRejected() {
        givenAccount(EMAIL, DISPLAY_NAME, PASSWORD);

        Response response = login(EMAIL, "Wrong1234", false);

        assertNull(response.getHeader("WWW-Authenticate"));
    }

    private static String repeat(char character, int count) {
        char[] chars = new char[count];
        Arrays.fill(chars, character);
        return new String(chars);
    }
}
