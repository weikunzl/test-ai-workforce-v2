package com.tw.auction.authentication.session;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

/**
 * 会话仓储。主键即令牌摘要，按摘要查找直接用 {@link #findById(Object)}。
 */
public interface LoginSessionRepository extends JpaRepository<LoginSession, String> {

    /** 定时清理用：删除 expires_at 早于给定时刻的行。走 expires_at 索引。 */
    @Modifying
    @Query("delete from LoginSession s where s.expiresAt < :now")
    int deleteByExpiresAtBefore(@Param("now") Instant now);
}
