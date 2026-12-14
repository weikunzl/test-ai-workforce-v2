package com.tw.auction.authentication.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * 认证相关的基础 bean：应用里唯一的「现在几点」来源（design D-5）。
 * 测试里用 @Primary 的 MutableClock 覆盖它。
 */
@Configuration
public class AuthenticationConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
