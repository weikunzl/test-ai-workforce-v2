package com.tw.auction.authentication;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import io.restassured.response.Response;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import com.tw.auction.authentication.account.UserAccount;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.context.annotation.Import;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 任务 2.7（L3 + 日志断言，design D-6）：解析异常 400 不回显请求原文；人为异常 500 固定文案 + ERROR 堆栈；
 * 登录成功 / 登录失败 / 解析异常三条路径的日志都不含密码原文和请求体。
 */
@Import(ErrorHandlingFunctionalTest.ThrowingEndpointConfiguration.class)
class ErrorHandlingFunctionalTest extends FunctionalTestBase {

    private static final String EMAIL = "acc@x.com";

    private static final String PASSWORD = "Abc12345";

    private static final String FIXED_500_MESSAGE = "系统繁忙，请稍后再试";

    private static final String BOOM_PATH = "/api/test/boom";

    private static final String INTERNAL_DETAIL = "internal-detail-marker-abc";

    private static final String ADVICE_LOGGER = "com.tw.auction.configration.config.ControllerAdvice";

    private Logger applicationLogger;

    private Level previousLevel;

    private ListAppender<ILoggingEvent> appender;

    /** 只在功能测试上下文里存在的接口：人为抛异常，用来验证 500 兜底。 */
    @RestController
    static class ThrowingTestController {

        @GetMapping(BOOM_PATH)
        public String boom() {
            throw new IllegalStateException(INTERNAL_DETAIL);
        }
    }

    @TestConfiguration
    static class ThrowingEndpointConfiguration {

        @Bean
        ThrowingTestController throwingTestController() {
            return new ThrowingTestController();
        }
    }

    @BeforeEach
    void captureApplicationLogs() {
        applicationLogger = (Logger) LoggerFactory.getLogger("com.tw.auction");
        previousLevel = applicationLogger.getLevel();
        appender = new ListAppender<>();
        appender.start();
        applicationLogger.addAppender(appender);
        applicationLogger.setLevel(Level.INFO);
    }

    @AfterEach
    void releaseApplicationLogs() {
        applicationLogger.detachAppender(appender);
        applicationLogger.setLevel(previousLevel);
        appender.stop();
    }

    @Test
    void test_returns400WithoutEcho_whenBodyIsNotJson() {
        givenAccount(EMAIL, "阮文A", PASSWORD);
        String rawBody = "not json at all " + PASSWORD;

        Response response = given().contentType("application/json").body(rawBody).when().post(LOGIN_PATH);

        assertEquals(400, response.statusCode());
        assertEquals("invalid_parameter", response.jsonPath().getString("error_code"));
        assertFalse(response.asString().contains(PASSWORD), "响应不能回显被拒绝的内容");
        assertFalse(response.asString().contains("not json"), "响应不能回显被拒绝的内容");
        assertFalse(response.asString().contains("HttpMessageNotReadableException"), "响应不能带异常类型");
        assertFalse(response.asString().contains("JSON parse error"), "响应不能带异常原文");
        assertEquals("请求格式不正确", response.jsonPath().getString("message"));
    }

    @Test
    void test_returns400WithoutEcho_whenPasswordIsTooLong() {
        givenAccount(EMAIL, "阮文A", PASSWORD);
        String tooLongPassword = repeat('Z', 32) + repeat('9', 33);

        Response response = login(EMAIL, tooLongPassword, false);

        assertEquals(400, response.statusCode());
        assertEquals("invalid_parameter", response.jsonPath().getString("error_code"));
        assertFalse(response.asString().contains(tooLongPassword));
        assertFalse(response.asString().contains("Size"), "响应不能带异常原文");
        assertEquals("密码长度不能超过 64 个字符", response.jsonPath().getString("message"));
    }

    @Test
    void test_returns500WithFixedMessageAndLogsStack_whenControllerThrows() {
        givenAccount(EMAIL, "阮文A", PASSWORD);
        String token = givenSession(givenAccount("other@x.com", "阮文B", PASSWORD).getId(), false);

        Response response = getWithSession(BOOM_PATH, token);

        assertEquals(500, response.statusCode());
        assertEquals("unknown_error", response.jsonPath().getString("error_code"));
        assertEquals(FIXED_500_MESSAGE, response.jsonPath().getString("message"));
        assertFalse(response.asString().contains(INTERNAL_DETAIL), "响应不能带异常信息");
        assertFalse(response.asString().contains("IllegalStateException"), "响应不能带异常类型");

        List<ILoggingEvent> errors = eventsAt(Level.ERROR).stream()
                .filter(event -> ADVICE_LOGGER.equals(event.getLoggerName()))
                .collect(Collectors.toList());
        assertEquals(1, errors.size(), "兜底应记一条 ERROR");
        assertNotNull(errors.get(0).getThrowableProxy(), "ERROR 应带堆栈");
        assertEquals(INTERNAL_DETAIL, errors.get(0).getThrowableProxy().getMessage());
    }

    @Test
    void test_logsSuccessWithoutPassword_whenLoginSucceeds() {
        UserAccount account = givenAccount(EMAIL, "阮文A", PASSWORD);

        assertEquals(200, login(EMAIL, PASSWORD, false).statusCode());

        assertTrue(eventsAt(Level.INFO).stream().anyMatch(event -> event.getFormattedMessage().contains("登录成功")
                && event.getFormattedMessage().contains(account.getId())), "应记登录成功 accountId");
        assertNoLogContainsSecret();
    }

    @Test
    void test_logsFailureWithoutPassword_whenLoginIsRejected() {
        givenAccount(EMAIL, "阮文A", PASSWORD);

        assertEquals(401, login(EMAIL, "Wrong1234", false).statusCode());

        assertTrue(eventsAt(Level.WARN).stream().anyMatch(event -> event.getFormattedMessage().contains("登录失败")
                && event.getFormattedMessage().contains("wrong_password")), "应记登录失败及原因");
        assertNoLogContainsSecret("Wrong1234");
    }

    @Test
    void test_logsParseErrorWithoutPassword_whenBodyIsUnparseable() {
        givenAccount(EMAIL, "阮文A", PASSWORD);
        String bodyWithSecret = "{\"email\":\"" + EMAIL + "\",\"password\":\"" + PASSWORD + "\",";
        Response response = given().contentType("application/json").body(bodyWithSecret).when().post(LOGIN_PATH);

        assertEquals(400, response.statusCode());
        List<ILoggingEvent> warnings = eventsAt(Level.WARN).stream()
                .filter(event -> ADVICE_LOGGER.equals(event.getLoggerName()))
                .collect(Collectors.toList());
        assertEquals(1, warnings.size(), "解析异常应记一条 WARN");
        assertEquals("请求格式不正确 type=HttpMessageNotReadableException fields=", warnings.get(0).getFormattedMessage());
        assertFalse(warnings.get(0).getFormattedMessage().contains(EMAIL), "日志不带请求体（邮箱也在请求体里）");
        assertNoLogContainsSecret();
    }

    /** 捕获到的每条日志（格式化文本、参数、异常信息）都不能含密码原文，也不能含请求体的片段。 */
    private void assertNoLogContainsSecret(String... extraSecrets) {
        String[] secrets = Arrays.copyOf(extraSecrets, extraSecrets.length + 1);
        secrets[extraSecrets.length] = PASSWORD;
        for (ILoggingEvent event : appender.list) {
            String text = event.getFormattedMessage() + " " + renderArguments(event) + " " + renderThrowable(event);
            for (String secret : secrets) {
                assertFalse(text.contains(secret), "日志不得含敏感内容：level=" + event.getLevel() + " logger=" + event.getLoggerName());
            }
            assertFalse(text.contains("\"password\""), "日志不得含请求体片段：level=" + event.getLevel() + " logger=" + event.getLoggerName());
        }
    }

    private static String renderArguments(ILoggingEvent event) {
        Object[] arguments = event.getArgumentArray();
        if (arguments == null) {
            return "";
        }
        return Arrays.stream(arguments).map(String::valueOf).collect(Collectors.joining(" "));
    }

    private static String renderThrowable(ILoggingEvent event) {
        return event.getThrowableProxy() == null ? "" : String.valueOf(event.getThrowableProxy().getMessage());
    }

    private List<ILoggingEvent> eventsAt(Level level) {
        return appender.list.stream().filter(event -> level.equals(event.getLevel())).collect(Collectors.toList());
    }

    private static String repeat(char character, int count) {
        char[] chars = new char[count];
        Arrays.fill(chars, character);
        return new String(chars);
    }
}
