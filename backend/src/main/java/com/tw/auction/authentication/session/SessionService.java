package com.tw.auction.authentication.session;

import com.tw.auction.authentication.SessionExpiryPolicy;
import lombok.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * 会话的建立、校验与吊销（design D-7）。所有「现在几点」都从 {@link Clock} 取。
 */
@Service
public class SessionService {

    private final LoginSessionRepository loginSessionRepository;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public SessionService(LoginSessionRepository loginSessionRepository, Clock clock) {
        this.loginSessionRepository = loginSessionRepository;
        this.clock = clock;
    }

    /** 新建会话：库里只存令牌摘要，原文只在返回值里出现一次，由调用方写进 Cookie。 */
    @Transactional
    public IssuedSession start(String accountId, boolean keepLogin) {
        Instant now = clock.instant();
        String token = SessionTokens.generate(random);
        LoginSession session = new LoginSession(SessionTokens.digest(token), accountId, keepLogin, now, now,
                SessionExpiryPolicy.expiresAt(now, keepLogin));
        return new IssuedSession(token, loginSessionRepository.save(session));
    }

    /**
     * 按 Cookie 里的令牌找会话（design D-7）。过期会话被再次出示时当场删行、按未登录处理（惰性删除）；
     * 有效会话只在距 last_seen_at 超过 60 秒时才刷新它，写库频率有上限。
     */
    @Transactional
    public Optional<LoginSession> authenticate(String token) {
        if (token == null) {
            return Optional.empty();
        }
        Optional<LoginSession> found = loginSessionRepository.findById(SessionTokens.digest(token));
        if (!found.isPresent()) {
            return Optional.empty();
        }
        LoginSession session = found.get();
        Instant now = clock.instant();
        if (!SessionExpiryPolicy.isValid(now, session)) {
            loginSessionRepository.delete(session);
            return Optional.empty();
        }
        if (SessionExpiryPolicy.shouldRefreshLastSeen(now, session.getLastSeenAt())) {
            session.touch(now);
        }
        return Optional.of(session);
    }

    /** 吊销这一处的会话；令牌本来就不存在时什么都不做，登出才能做到幂等的 204。 */
    @Transactional
    public void revoke(String token) {
        loginSessionRepository.findById(SessionTokens.digest(token)).ifPresent(loginSessionRepository::delete);
    }

    /** 定时清理：删掉 expires_at 已过的行，返回删了几行。 */
    @Transactional
    public int deleteExpired() {
        return loginSessionRepository.deleteByExpiresAtBefore(clock.instant());
    }

    @Value
    public static class IssuedSession {
        String token;
        LoginSession session;
    }
}
