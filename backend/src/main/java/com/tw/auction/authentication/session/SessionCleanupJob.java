package com.tw.auction.authentication.session;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 过期会话的定时清理（design D-7）：每小时一次，删除 expires_at 已过的行。
 * 惰性删除只在过期令牌被再次出示时发生，这一步兜底清掉再也没人出示的死行。
 * 按 expires_at 的时间条件删除，多实例同时跑也无害。
 */
@Component
public class SessionCleanupJob {

    /** 每小时一次。 */
    public static final long INTERVAL_MILLIS = 3600000L;

    private final SessionService sessionService;

    public SessionCleanupJob(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    @Scheduled(fixedDelay = INTERVAL_MILLIS)
    public void run() {
        sessionService.deleteExpired();
    }
}
