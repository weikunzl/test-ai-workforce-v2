package com.tw.auction.authentication;

import com.tw.auction.authentication.session.LoginSession;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 任务 1.4：会话有效期（design D-7）。纯计算，时刻直接传入（L1）。
 *
 * <pre>
 * 有效 ⇔ now &lt; expires_at 且 ( keep_login 或 now − last_seen_at &lt; 30 分钟 )
 * expires_at = 登录时刻 + (keep_login ? 30 天 : 12 小时)
 * last_seen_at 仅当 now − last_seen_at &gt; 60 秒才刷新
 * </pre>
 */
class SessionExpiryPolicyTest {

    private static final Instant LOGIN_AT = Instant.parse("2026-12-14T00:00:00Z");

    @Test
    void test_staysValid_whenLastActivityWas25MinutesAgoWithoutKeepLogin() {
        LoginSession session = sessionWithoutKeepLogin(LOGIN_AT.plus(Duration.ofMinutes(20)));

        assertTrue(SessionExpiryPolicy.isValid(LOGIN_AT.plus(Duration.ofMinutes(45)), session));
    }

    @Test
    void test_expires_whenIdleForExactly30MinutesWithoutKeepLogin() {
        LoginSession session = sessionWithoutKeepLogin(LOGIN_AT);

        assertFalse(SessionExpiryPolicy.isValid(LOGIN_AT.plus(Duration.ofMinutes(30)), session));
    }

    @Test
    void test_expires_whenIdleFor31MinutesWithoutKeepLogin() {
        LoginSession session = sessionWithoutKeepLogin(LOGIN_AT);

        assertFalse(SessionExpiryPolicy.isValid(LOGIN_AT.plus(Duration.ofMinutes(31)), session));
    }

    @Test
    void test_expires_when12HoursElapsedSinceLoginWithoutKeepLogin() {
        LoginSession session = sessionWithoutKeepLogin(LOGIN_AT.plus(Duration.ofHours(11)));

        assertFalse(SessionExpiryPolicy.isValid(LOGIN_AT.plus(Duration.ofHours(12)), session));
    }

    @Test
    void test_staysValid_whenKeepLoginAnd29DaysElapsed() {
        LoginSession session = sessionWithKeepLogin(LOGIN_AT);

        assertTrue(SessionExpiryPolicy.isValid(LOGIN_AT.plus(Duration.ofDays(29)), session));
    }

    @Test
    void test_expires_whenKeepLoginAnd30DaysElapsed() {
        LoginSession session = sessionWithKeepLogin(LOGIN_AT);

        assertFalse(SessionExpiryPolicy.isValid(LOGIN_AT.plus(Duration.ofDays(30)).plus(Duration.ofMinutes(1)), session));
    }

    @Test
    void test_ignoresIdleTimeout_whenKeepLogin() {
        LoginSession session = sessionWithKeepLogin(LOGIN_AT);

        assertTrue(SessionExpiryPolicy.isValid(LOGIN_AT.plus(Duration.ofMinutes(31)), session));
    }

    @Test
    void test_setsExpiry12HoursAfterLogin_whenNotKeepLogin() {
        assertEquals(LOGIN_AT.plus(Duration.ofHours(12)), SessionExpiryPolicy.expiresAt(LOGIN_AT, false));
    }

    @Test
    void test_setsExpiry30DaysAfterLogin_whenKeepLogin() {
        assertEquals(LOGIN_AT.plus(Duration.ofDays(30)), SessionExpiryPolicy.expiresAt(LOGIN_AT, true));
    }

    @Test
    void test_doesNotRefreshLastSeen_whenItIs30SecondsBehind() {
        assertFalse(SessionExpiryPolicy.shouldRefreshLastSeen(LOGIN_AT.plusSeconds(30), LOGIN_AT));
    }

    @Test
    void test_refreshesLastSeen_whenItIs61SecondsBehind() {
        assertTrue(SessionExpiryPolicy.shouldRefreshLastSeen(LOGIN_AT.plusSeconds(61), LOGIN_AT));
    }

    private static LoginSession sessionWithoutKeepLogin(Instant lastSeenAt) {
        return new LoginSession("session-1", "account-1", false, LOGIN_AT, lastSeenAt,
                LOGIN_AT.plus(Duration.ofHours(12)));
    }

    private static LoginSession sessionWithKeepLogin(Instant lastSeenAt) {
        return new LoginSession("session-1", "account-1", true, LOGIN_AT, lastSeenAt,
                LOGIN_AT.plus(Duration.ofDays(30)));
    }
}
