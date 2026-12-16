package com.tw.auction.authentication;

import com.tw.auction.authentication.session.LoginSession;

import java.time.Duration;
import java.time.Instant;

/**
 * 会话有效期（design D-7）。纯计算，不依赖 Clock、Spring 或数据库；调用方把当前时刻传进来。
 *
 * <pre>
 * 有效 ⇔ now &lt; expires_at 且 ( keep_login 或 now − last_seen_at &lt; 30 分钟 )
 * expires_at = 登录时刻 + (keep_login ? 30 天 : 12 小时)
 * last_seen_at 仅当 now − last_seen_at &gt; 60 秒才刷新
 * </pre>
 */
public final class SessionExpiryPolicy {

    /** 未保持登录时的空闲时限。 */
    public static final Duration IDLE_TIMEOUT = Duration.ofMinutes(30);

    /** 未保持登录时自登录起的上限。 */
    public static final Duration MAX_LIFETIME = Duration.ofHours(12);

    /** 保持登录时自登录起的上限。 */
    public static final Duration KEEP_LOGIN_LIFETIME = Duration.ofDays(30);

    /** last_seen_at 的刷新间隔：落后不超过这么久时不写库。 */
    public static final Duration LAST_SEEN_REFRESH_INTERVAL = Duration.ofSeconds(60);

    private SessionExpiryPolicy() {
    }

    public static Instant expiresAt(Instant loginAt, boolean keepLogin) {
        return loginAt.plus(keepLogin ? KEEP_LOGIN_LIFETIME : MAX_LIFETIME);
    }

    public static boolean isValid(Instant now, LoginSession session) {
        if (!now.isBefore(session.getExpiresAt())) {
            return false;
        }
        Duration idle = Duration.between(session.getLastSeenAt(), now);
        return session.isKeepLogin() || idle.compareTo(IDLE_TIMEOUT) < 0;
    }

    public static boolean shouldRefreshLastSeen(Instant now, Instant lastSeenAt) {
        return Duration.between(lastSeenAt, now).compareTo(LAST_SEEN_REFRESH_INTERVAL) > 0;
    }
}
