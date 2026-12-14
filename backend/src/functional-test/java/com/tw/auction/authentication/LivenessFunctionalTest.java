package com.tw.auction.authentication;

import com.tw.auction.authentication.account.UserAccount;
import com.tw.auction.authentication.session.SessionTokens;
import io.restassured.http.Header;
import io.restassured.response.Response;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 任务 2.8（L3）：存活检查（design D-10）：固定 200 + {"status":"UP"}，不碰数据库，响应里没有任何环境或业务信息。
 */
class LivenessFunctionalTest extends FunctionalTestBase {

    private static final String EXPECTED_BODY = "{\"status\":\"UP\"}";

    private static final int CALLS = 100;

    /** 容器与框架会加的通用头；除此之外出现任何头都算泄露信息。 */
    private static final Set<String> ALLOWED_HEADER_NAMES = new HashSet<>(Arrays.asList(
            "Content-Type", "Content-Length", "Transfer-Encoding", "Date", "Cache-Control", "Pragma", "Expires",
            "X-Content-Type-Options", "X-Frame-Options", "X-XSS-Protection", "Connection", "Keep-Alive", "Vary",
            "Server"));

    private static final List<String> PROTECTED_TABLES = Arrays.asList("user_account", "login_session", "admin_init_lock");

    @Test
    void test_returns200WithExactBodyEveryTime_whenCalled100TimesWithoutSession() {
        for (int call = 1; call <= CALLS; call++) {
            Response response = given().when().get(LIVENESS_PATH);

            assertEquals(200, response.statusCode(), "第 " + call + " 次调用");
            assertEquals(EXPECTED_BODY, response.asString(), "第 " + call + " 次调用的响应体应恰为约定内容");
            assertTrue(response.getContentType().startsWith("application/json"), response.getContentType());
        }
    }

    @Test
    void test_leavesDatabaseUntouched_whenCalled100TimesWithAndWithoutSession() {
        UserAccount account = givenAccount("acc@x.com", "阮文A", "Abc12345");
        String token = givenSession(account.getId(), false);
        List<Integer> countsBefore = countsOf(PROTECTED_TABLES);
        Instant lastSeenBefore = lastSeenAtOf(token);

        for (int call = 1; call <= CALLS; call++) {
            Response response = call % 2 == 0 ? getWithSession(LIVENESS_PATH, token) : given().get(LIVENESS_PATH);
            assertEquals(200, response.statusCode(), "第 " + call + " 次调用");
        }

        assertEquals(countsBefore, countsOf(PROTECTED_TABLES), "调用前后三张表的行数不变");
        assertTrue(sessionRowExists(token));
        assertEquals(lastSeenBefore, lastSeenAtOf(token), "存活检查不算用户活动，不能刷新 last_seen_at");
    }

    @Test
    void test_carriesNoBusinessInformationInHeaders_whenCalled() {
        givenAccount("acc@x.com", "阮文A", "Abc12345");

        Response response = given().when().get(LIVENESS_PATH);

        Set<String> headerNames = StreamSupport.stream(response.getHeaders().spliterator(), false)
                .map(Header::getName).map(name -> name.toLowerCase()).collect(Collectors.toSet());
        Set<String> allowed = ALLOWED_HEADER_NAMES.stream().map(name -> name.toLowerCase()).collect(Collectors.toSet());
        assertTrue(allowed.containsAll(headerNames), "出现了约定之外的头，可能带业务或环境信息：" + headerNames);
        assertEquals(1, response.jsonPath().getMap("$").keySet().size(), "响应体只有 status 一个字段");
    }

    private List<Integer> countsOf(List<String> tables) {
        return tables.stream().map(this::rowCount).collect(Collectors.toList());
    }

    private Instant lastSeenAtOf(String token) {
        Timestamp lastSeen = jdbcTemplate.queryForObject(
                "SELECT last_seen_at FROM login_session WHERE id = ?", Timestamp.class,
                SessionTokens.digest(token));
        return lastSeen.toInstant();
    }
}
