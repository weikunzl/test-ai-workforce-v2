package com.tw.auction.authentication.web;

import com.tw.auction.authentication.session.LoginSession;
import com.tw.auction.authentication.session.SessionService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collections;

/**
 * Cookie 会话过滤器（design D-5）：读 AUTH_SESSION Cookie → 校验会话 → 把 accountId 放进安全上下文。
 * 校验只看会话表，不读 user_account.enabled，所以停用账号不改变已有登录。
 */
public class SessionCookieFilter extends OncePerRequestFilter {

    public static final String COOKIE_NAME = "AUTH_SESSION";

    private final SessionService sessionService;
    private final WebAuthenticationDetailsSource detailsSource = new WebAuthenticationDetailsSource();

    public SessionCookieFilter(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            sessionService.authenticate(cookieToken(request)).ifPresent(session ->
                    SecurityContextHolder.getContext().setAuthentication(authenticationOf(session, request)));
        }
        chain.doFilter(request, response);
    }

    private Authentication authenticationOf(LoginSession session, HttpServletRequest request) {
        PreAuthenticatedAuthenticationToken authentication =
                new PreAuthenticatedAuthenticationToken(session.getAccountId(), null, Collections.emptyList());
        authentication.setDetails(detailsSource.buildDetails(request));
        return authentication;
    }

    static String cookieToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (COOKIE_NAME.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
