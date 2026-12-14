package com.tw.auction.authentication.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;

/**
 * 认证相关的基础 bean：应用里唯一的「现在几点」来源（design D-5）和密码编码器（design D-7）。
 * 测试里用 @Primary 的 MutableClock 覆盖时钟。每小时一次的过期会话清理（design D-7）只在 Web 方式下调度，
 * 见 {@link SessionCleanupScheduling}。
 */
@Configuration
public class AuthenticationConfig {

    /** BCrypt 强度 10：输出 60 字符，无 {bcrypt} 前缀，列宽留到 100 以便将来换算法不改表。 */
    public static final int BCRYPT_STRENGTH = 10;

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(BCRYPT_STRENGTH);
    }

    /**
     * 定时清理只在 Web（服务）方式下开启：常驻的服务实例才需要每小时的兜底清理。
     * {@code init-admin} 命令行方式（design D-9，{@code WebApplicationType.NONE}）是一次性进程，只装配 CLI 需要的 bean，
     * 不开调度——否则 {@code @Scheduled(fixedDelay)} 会在启动瞬间先跑一次清理，并可能与进程退出时的上下文关闭撞在一起
     * （清理事务收尾时数据源已被销毁，留下一条 ERROR 日志）。
     */
    @Configuration
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @EnableScheduling
    static class SessionCleanupScheduling {
    }
}
