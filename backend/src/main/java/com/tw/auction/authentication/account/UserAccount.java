package com.tw.auction.authentication.account;

import com.tw.auction.authentication.EmailNormalizer;
import lombok.Getter;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;
import java.time.Instant;

/**
 * 账号（design D-7）。邮箱在构造时经 {@link EmailNormalizer} 规范化，之后不可变；
 * 可变的只有启用状态。
 */
@Entity
@Table(name = "user_account")
@Getter
public class UserAccount {

    @Id
    @Column(name = "id", length = 32, nullable = false)
    private String id;

    @Column(name = "email", length = 254, nullable = false)
    private String email;

    @Column(name = "display_name", length = 100, nullable = false)
    private String displayName;

    @Column(name = "password_hash", length = 100, nullable = false)
    private String passwordHash;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Column(name = "is_system_admin", nullable = false)
    private boolean systemAdmin;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected UserAccount() {
    }

    private UserAccount(String id, String email, String displayName, String passwordHash,
                        boolean enabled, boolean systemAdmin, Instant createdAt) {
        this.id = id;
        this.email = email;
        this.displayName = displayName;
        this.passwordHash = passwordHash;
        this.enabled = enabled;
        this.systemAdmin = systemAdmin;
        this.createdAt = createdAt;
    }

    /**
     * 新建一个启用的账号。邮箱按 {@link EmailNormalizer#normalize(String)} 规范化后保存，唯一索引建在这个值上。
     *
     * @param passwordHash 已经哈希过的密码，不是原文
     */
    public static UserAccount register(String id, String email, String displayName, String passwordHash,
                                       boolean systemAdmin, Instant createdAt) {
        return new UserAccount(id, EmailNormalizer.normalize(email), displayName, passwordHash,
                true, systemAdmin, createdAt);
    }

    public void enable() {
        this.enabled = true;
    }

    public void disable() {
        this.enabled = false;
    }
}
