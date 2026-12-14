package com.tw.auction.authentication;

import com.tw.auction.authentication.account.UserAccount;
import com.tw.auction.authentication.session.SessionCleanupJob;
import com.tw.auction.authentication.session.SessionTokens;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 任务 2.5（L3）：有效期计算、last_seen_at 刷新、惰性删除、每小时清理（design D-7）。
 * 所有时间点都靠 {@link MutableClock} 推进，不等待真实时间。
 */
class SessionExpiryFunctionalTest extends FunctionalTestBase {

    private static final String EMAIL = "acc@x.com";

    private static final String PASSWORD = "Abc12345";

    @Autowired
    private SessionCleanupJob sessionCleanupJob;

    /** 只有开了 @EnableScheduling 这个后置处理器才会注册，它能列出容器里全部定时任务；没开时为 null，由用例自己断言。 */
    @Autowired(required = false)
    private ScheduledAnnotationBeanPostProcessor scheduledTaskProcessor;

    @Test
    void test_succeedsAtMinute29AndIsRejectedAtMinute31_whenNoKeepLogin() {
        givenAccount(EMAIL, "阮文A", PASSWORD);
        String probedAt29 = sessionTokenOf(login(EMAIL, PASSWORD, false));
        String untouchedUntil31 = sessionTokenOf(login(EMAIL, PASSWORD, false));

        advance(Duration.ofMinutes(29));
        assertEquals(200, getWithSession(ME_PATH, probedAt29).statusCode(), "距最后一次活动 29 分钟仍有效");

        advance(Duration.ofMinutes(2));
        assertEquals(401, getWithSession(ME_PATH, untouchedUntil31).statusCode(), "距最后一次活动 31 分钟应失效");
        assertFalse(sessionRowExists(untouchedUntil31), "过期会话被再次出示后应删行");
    }

    @Test
    void test_staysLoggedInAtMinute45_whenOperatedOnceAtMinute20() {
        givenAccount(EMAIL, "阮文A", PASSWORD);
        String token = sessionTokenOf(login(EMAIL, PASSWORD, false));

        advance(Duration.ofMinutes(20));
        assertEquals(200, getWithSession(ME_PATH, token).statusCode());

        advance(Duration.ofMinutes(25));
        assertEquals(200, getWithSession(ME_PATH, token).statusCode());
    }

    @Test
    void test_isRejectedAfterTwelveHours_whenNoKeepLoginAndContinuouslyActive() {
        givenAccount(EMAIL, "阮文A", PASSWORD);
        String token = sessionTokenOf(login(EMAIL, PASSWORD, false));

        // 每 29 分钟操作一次，一直操作到 11 小时 36 分，空闲时限始终没有触发。
        for (int probe = 1; probe <= 24; probe++) {
            advance(Duration.ofMinutes(29));
            assertEquals(200, getWithSession(ME_PATH, token).statusCode(), "第 " + probe + " 次操作应成功");
        }

        advance(Duration.ofMinutes(23));
        assertEquals(200, getWithSession(ME_PATH, token).statusCode(), "11 小时 59 分仍有效");

        advance(Duration.ofMinutes(2));
        assertEquals(401, getWithSession(ME_PATH, token).statusCode(), "12 小时零 1 分应失效");
        assertFalse(sessionRowExists(token));
    }

    @Test
    void test_isRejectedAfterThirtyDays_whenKeepLogin() {
        givenAccount(EMAIL, "阮文A", PASSWORD);
        String token = sessionTokenOf(login(EMAIL, PASSWORD, true));

        advance(Duration.ofDays(29));
        assertEquals(200, getWithSession(ME_PATH, token).statusCode(), "第 29 天仍有效");

        advance(Duration.ofDays(1).plus(Duration.ofMinutes(1)));
        assertEquals(401, getWithSession(ME_PATH, token).statusCode(), "第 30 天零 1 分应失效");
        assertFalse(sessionRowExists(token));
    }

    @Test
    void test_doesNotAffectOtherSession_whenOneSessionExpires() {
        givenAccount(EMAIL, "阮文A", PASSWORD);
        String browserA = sessionTokenOf(login(EMAIL, PASSWORD, false));

        advance(Duration.ofMinutes(29));
        String browserB = sessionTokenOf(login(EMAIL, PASSWORD, false));

        advance(Duration.ofMinutes(2));
        assertEquals(401, getWithSession(ME_PATH, browserA).statusCode());
        assertEquals(200, getWithSession(ME_PATH, browserB).statusCode());
        assertFalse(sessionRowExists(browserA));
        assertTrue(sessionRowExists(browserB));
        assertEquals(1, rowCount("login_session"));
    }

    @Test
    void test_deletesRowOnPresentation_whenSessionExpiredWithoutBeingTouched() {
        givenAccount(EMAIL, "阮文A", PASSWORD);
        String token = sessionTokenOf(login(EMAIL, PASSWORD, false));

        advance(Duration.ofMinutes(31));
        assertTrue(sessionRowExists(token), "没有请求时过期行还在，删除是惰性的");

        assertEquals(401, getWithSession(ME_PATH, token).statusCode());
        assertFalse(sessionRowExists(token), "再次出示后删行");
    }

    @Test
    void test_refreshesLastSeenAtMostOnce_whenTenRequestsArriveWithinRefreshInterval() {
        givenAccount(EMAIL, "阮文A", PASSWORD);
        String token = sessionTokenOf(login(EMAIL, PASSWORD, false));
        assertEquals(NOW, lastSeenAtOf(token), "登录时 last_seen_at 等于登录时刻");

        for (int request = 1; request <= 10; request++) {
            advance(request == 1 ? Duration.ofSeconds(61) : Duration.ofSeconds(1));
            assertEquals(200, getWithSession(ME_PATH, token).statusCode(), "第 " + request + " 次请求应成功");
        }

        assertEquals(NOW.plus(Duration.ofSeconds(61)), lastSeenAtOf(token),
                "10 次请求里只有第 1 次距上次超过 60 秒，last_seen_at 最多被写这一次");
    }

    @Test
    void test_deletesOnlyExpiredSessions_whenCleanupJobRuns() {
        UserAccount account = givenAccount(EMAIL, "阮文A", PASSWORD);
        String expired = "expired-token";
        String expiring = "expiring-token";
        givenSessionRow(expired, account.getId(), false, NOW.minus(Duration.ofHours(13)),
                NOW.minus(Duration.ofHours(13)), NOW.minus(Duration.ofMinutes(1)));
        givenSessionRow(expiring, account.getId(), false, NOW.minus(Duration.ofHours(11)),
                NOW.minus(Duration.ofHours(11)), NOW.plus(Duration.ofHours(1)));
        String fresh = givenSession(account.getId(), false);

        sessionCleanupJob.run();

        assertFalse(sessionRowExists(expired), "expires_at 已过的行应被删除");
        assertTrue(sessionRowExists(expiring), "expires_at 未到的行应保留");
        assertTrue(sessionRowExists(fresh));
        assertEquals(2, rowCount("login_session"));
    }

    @Test
    void test_runsHourly_whenSchedulingIsEnabled() throws NoSuchMethodException {
        Scheduled scheduled = SessionCleanupJob.class.getMethod("run").getAnnotation(Scheduled.class);
        assertNotNull(scheduled, "清理任务应带 @Scheduled");
        assertEquals(3600000L, scheduled.fixedDelay());

        assertNotNull(scheduledTaskProcessor, "应开启 @EnableScheduling，否则 @Scheduled 不生效");
        assertEquals(1, scheduledTaskProcessor.getScheduledTasks().size(), "容器里应注册一个定时任务");
    }

    private Instant lastSeenAtOf(String token) {
        Timestamp lastSeen = jdbcTemplate.queryForObject(
                "SELECT last_seen_at FROM login_session WHERE id = ?", Timestamp.class,
                SessionTokens.digest(token));
        return lastSeen.toInstant();
    }
}
