package com.tw.auction.authentication.session;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 会话仓储。主键即令牌摘要，按摘要查找直接用 {@link #findById(Object)}。
 */
public interface LoginSessionRepository extends JpaRepository<LoginSession, String> {
}
