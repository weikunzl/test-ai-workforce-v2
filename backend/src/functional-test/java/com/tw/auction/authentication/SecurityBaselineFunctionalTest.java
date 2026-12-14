package com.tw.auction.authentication;

import ch.qos.logback.classic.spi.ILoggingEvent;
import io.restassured.response.Response;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 任务 2.1（L3）：安全链落地后的基线。存活检查与登录 / 登出不要求登录，其余路径默认要求登录；
 * 未登录访问受保护路径得 401 unauthenticated 且不带 WWW-Authenticate；有效会话能通过安全链；
 * 启动日志里没有 Boot 自动生成的密码。
 */
class SecurityBaselineFunctionalTest extends FunctionalTestBase {

    private static final String UNAUTHENTICATED = "unauthenticated";

    @Test
    void test_returns200_whenLivenessIsCalledWithoutLogin() {
        Response response = given().when().get(LIVENESS_PATH);

        assertEquals(200, response.statusCode());
    }

    @Test
    void test_returns401WithUnauthenticatedCode_whenMeIsCalledWithoutLogin() {
        Response response = given().when().get(ME_PATH);

        assertEquals(401, response.statusCode());
        assertEquals(UNAUTHENTICATED, response.jsonPath().getString("error_code"));
    }

    @Test
    void test_hasNoWwwAuthenticateHeader_whenUnauthenticatedRequestIsRejected() {
        Response response = given().when().get(ME_PATH);

        assertNull(response.getHeader("WWW-Authenticate"));
    }

    @Test
    void test_issuesNoSessionCookie_whenUnauthenticatedRequestIsRejected() {
        Response response = given().when().get(ME_PATH);

        assertNull(response.getHeader("Set-Cookie"));
    }

    @Test
    void test_returns401_whenSwaggerPathIsCalledWithoutLogin() {
        Response response = given().when().get("/v2/api-docs");

        assertEquals(401, response.statusCode());
        assertEquals(UNAUTHENTICATED, response.jsonPath().getString("error_code"));
    }

    @Test
    void test_returns404_whenUnknownPathIsCalledWithValidSession() {
        String token = givenSession(givenAccount("acc@x.com", "阮文A", "Abc12345").getId(), false);

        Response response = getWithSession("/api/no-such-path", token);

        assertEquals(404, response.statusCode());
    }

    @Test
    void test_returns401_whenUnknownPathIsCalledWithoutLogin() {
        Response response = given().when().get("/api/no-such-path");

        assertEquals(401, response.statusCode());
    }

    @Test
    void test_hasNoGeneratedSecurityPasswordInStartupLog_whenContextStarts() {
        List<ILoggingEvent> startupEvents = StartupLogCapture.events();

        assertTrue(startupEvents.stream().anyMatch(event -> event.getLoggerName().startsWith("org.springframework.")),
                "启动期间没有收集到 Spring 框架的 INFO 日志，说明级别没有提到 INFO，下面的断言不能成立");
        assertTrue(startupEvents.stream().map(ILoggingEvent::getFormattedMessage)
                        .noneMatch(message -> message.contains("Using generated security password")),
                "启动日志里出现了 Using generated security password");
    }
}
