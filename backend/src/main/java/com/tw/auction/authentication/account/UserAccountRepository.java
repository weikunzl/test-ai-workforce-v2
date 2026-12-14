package com.tw.auction.authentication.account;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserAccountRepository extends JpaRepository<UserAccount, String> {

    /** 按规范化后的邮箱（小写、无首尾空白）查找。 */
    Optional<UserAccount> findByEmail(String email);

    /** 是否已有启用的系统管理员：首个管理员的初始化只在没有时才能执行（design D-9）。 */
    boolean existsByEnabledTrueAndSystemAdminTrue();
}
