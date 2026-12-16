package com.tw.auction.authentication.session;

import lombok.Getter;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;
import java.time.Instant;

/**
 * 登录会话（design D-7）。主键是 Cookie 令牌的 SHA-256 十六进制摘要，库里不存令牌本身。
 */
@Entity
@Table(name = "login_session")
@Getter
public class LoginSession {

    @Id
    @Column(name = "id", length = 64, nullable = false)
    private String id;

    @Column(name = "account_id", length = 32, nullable = false)
    private String accountId;

    @Column(name = "keep_login", nullable = false)
    private boolean keepLogin;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected LoginSession() {
    }

    public LoginSession(String id, String accountId, boolean keepLogin,
                        Instant createdAt, Instant lastSeenAt, Instant expiresAt) {
        this.id = id;
        this.accountId = accountId;
        this.keepLogin = keepLogin;
        this.createdAt = createdAt;
        this.lastSeenAt = lastSeenAt;
        this.expiresAt = expiresAt;
    }

    /** 记一次活动时间。只给 SessionService 在校验会话时调用，刷新与否的规则在那边。 */
    void touch(Instant lastSeenAt) {
        this.lastSeenAt = lastSeenAt;
    }
}
