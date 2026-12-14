package com.tw.auction.authentication;

import com.tw.auction.authentication.account.UserAccount;
import com.tw.auction.authentication.account.UserAccountRepository;
import com.tw.auction.authentication.session.LoginSession;
import com.tw.auction.authentication.session.LoginSessionRepository;
import com.tw.auction.authentication.session.SessionService;
import com.tw.auction.authentication.session.SessionTokens;
import io.restassured.RestAssured;
import io.restassured.config.DecoderConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static io.restassured.RestAssured.given;

/**
 * L3 功能测试基类（design D-13）：RestAssured + 随机端口 + {@code @Primary} 的 {@link MutableClock}。
 * 每个用例开始前只清空 user_account、login_session 两张表（admin_init_lock 那一行是初始化加锁的前提，不能删），
 * 并把时钟拨回 {@link #NOW}。账号与会话只能经这里的夹具或被测接口产生，没有建用户的接口。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@ContextConfiguration(initializers = StartupLogCapture.class)
abstract class FunctionalTestBase {

    protected static final Instant NOW = Instant.parse("2026-12-14T08:00:00Z");

    protected static final String SESSION_COOKIE_NAME = "AUTH_SESSION";

    protected static final String ME_PATH = "/api/auth/me";

    protected static final String LOGIN_PATH = "/api/auth/login";

    protected static final String LOGOUT_PATH = "/api/auth/logout";

    protected static final String LIVENESS_PATH = "/api/health/liveness";

    /** 夹具账号统一使用的密码哈希：对一个随机 UUID 做 BCrypt(10) 的结果，原文不存在于任何地方。 */
    protected static final String FIXTURE_PASSWORD_HASH =
            "$2a$10$qqfzWz0B6BtubiJqi24BHuxwhgLJs9rkrIOdhRm5aVESIVolD39De";

    @LocalServerPort
    protected int port;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    protected UserAccountRepository userAccountRepository;

    @Autowired
    protected LoginSessionRepository loginSessionRepository;

    @Autowired
    protected SessionService sessionService;

    @Autowired
    protected MutableClock clock;

    @TestConfiguration
    static class MutableClockConfiguration {

        @Bean
        @Primary
        MutableClock mutableClock() {
            return new MutableClock(NOW);
        }
    }

    @BeforeEach
    void resetEnvironment() {
        jdbcTemplate.update("DELETE FROM login_session");
        jdbcTemplate.update("DELETE FROM user_account");
        clock.set(NOW);
        RestAssured.baseURI = "http://localhost";
        RestAssured.port = port;
        RestAssured.config = RestAssuredConfig.config()
                .decoderConfig(DecoderConfig.decoderConfig().defaultContentCharset(StandardCharsets.UTF_8));
    }

    protected UserAccount givenAccount(String email, String displayName) {
        UserAccount account = UserAccount.register(newId(), email, displayName, FIXTURE_PASSWORD_HASH, false,
                clock.instant());
        return userAccountRepository.saveAndFlush(account);
    }

    protected String givenSession(String accountId, boolean keepLogin) {
        return sessionService.start(accountId, keepLogin).getToken();
    }

    protected LoginSession givenSessionRow(String token, String accountId, boolean keepLogin, Instant createdAt,
                                           Instant lastSeenAt, Instant expiresAt) {
        return loginSessionRepository.saveAndFlush(new LoginSession(SessionTokens.digest(token), accountId, keepLogin,
                createdAt, lastSeenAt, expiresAt));
    }

    protected void advance(Duration duration) {
        clock.advance(duration);
    }

    protected int rowCount(String table) {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
        return count == null ? 0 : count;
    }

    protected boolean sessionRowExists(String token) {
        return loginSessionRepository.existsById(SessionTokens.digest(token));
    }

    protected Response getWithSession(String path, String token) {
        return given().cookie(SESSION_COOKIE_NAME, token).when().get(path);
    }

    protected Response postWithSession(String path, String token) {
        return given().cookie(SESSION_COOKIE_NAME, token).when().post(path);
    }

    protected static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
