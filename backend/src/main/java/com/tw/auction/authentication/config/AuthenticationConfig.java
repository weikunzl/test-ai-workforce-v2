package com.tw.auction.authentication.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;

/**
 * 认证相关的基础 bean：应用里唯一的「现在几点」来源（design D-5）和密码编码器（design D-7）。
 * 测试里用 @Primary 的 MutableClock 覆盖时钟。@EnableScheduling 是为每小时一次的过期会话清理（design D-7）。
 */
@Configuration
@EnableScheduling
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
}
