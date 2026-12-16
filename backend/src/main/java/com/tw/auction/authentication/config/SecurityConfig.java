package com.tw.auction.authentication.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tw.auction.authentication.session.SessionService;
import com.tw.auction.authentication.web.AuthController;
import com.tw.auction.authentication.web.LivenessController;
import com.tw.auction.authentication.web.SessionCookieFilter;
import com.tw.auction.authentication.web.UnauthenticatedEntryPoint;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.context.NullSecurityContextRepository;

/**
 * 安全架构（design D-5）：Spring Security 过滤链 + 自写 Cookie 会话过滤器，无状态，不创建、不使用 HttpSession。
 * 登录、登出、存活检查精确匹配放行，其余一律要求登录——swagger、actuator 之类以及今后新增的接口自动受保护。
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig extends WebSecurityConfigurerAdapter {

    private final SessionService sessionService;
    private final ObjectMapper objectMapper;

    public SecurityConfig(SessionService sessionService, ObjectMapper objectMapper) {
        this.sessionService = sessionService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void configure(HttpSecurity http) throws Exception {
        http
                .csrf().disable()
                .logout().disable()
                .requestCache().disable()
                .securityContext().securityContextRepository(new NullSecurityContextRepository())
                .and()
                .sessionManagement().sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                .and()
                .addFilterBefore(new SessionCookieFilter(sessionService), UsernamePasswordAuthenticationFilter.class)
                .authorizeRequests()
                .antMatchers(HttpMethod.POST, AuthController.LOGIN_PATH, AuthController.LOGOUT_PATH).permitAll()
                .antMatchers(HttpMethod.GET, LivenessController.PATH).permitAll()
                .anyRequest().authenticated()
                .and()
                .exceptionHandling().authenticationEntryPoint(new UnauthenticatedEntryPoint(objectMapper));
    }

    /**
     * 不参与登录流程（登录走 LoginService），只是让 Boot 的默认用户自动配置退避：
     * 没有它，启动时会生成一个随机密码并打进日志，违背「不预置密码」。
     */
    @Bean
    public UserDetailsService userDetailsService() {
        return username -> {
            throw new UsernameNotFoundException("本系统只支持邮箱密码登录");
        };
    }
}
