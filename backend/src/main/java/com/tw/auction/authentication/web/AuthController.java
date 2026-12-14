package com.tw.auction.authentication.web;

import com.tw.auction.authentication.LoginResult;
import com.tw.auction.authentication.LoginService;
import com.tw.auction.authentication.session.SessionService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;

/**
 * 登录 / 登出 / 当前用户接口（design D-6）。路径常量同时供安全配置做精确匹配。
 */
@RestController
public class AuthController {

    public static final String LOGIN_PATH = "/api/auth/login";

    public static final String LOGOUT_PATH = "/api/auth/logout";

    public static final String ME_PATH = "/api/auth/me";

    private final LoginService loginService;
    private final SessionService sessionService;

    public AuthController(LoginService loginService, SessionService sessionService) {
        this.loginService = loginService;
        this.sessionService = sessionService;
    }

    /**
     * 请求里已带着会话再登录：新登录成功后吊销旧会话，不留并存的会话；登录失败则旧会话原样保留。
     * 被拒绝的请求由 ControllerAdvice 统一转成 400 / 401 JSON。
     */
    @PostMapping(LOGIN_PATH)
    public ResponseEntity<AccountResponse> login(@Valid @RequestBody LoginRequest request,
                                                 @CookieValue(value = SessionCookieFilter.COOKIE_NAME, required = false)
                                                         String existingToken,
                                                 HttpServletRequest servletRequest) {
        LoginResult result = loginService.login(request.getEmail(), request.getPassword(), request.isKeepLogin());
        if (existingToken != null) {
            sessionService.revoke(existingToken);
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, SessionCookies.issue(result.getToken(), request.isKeepLogin(),
                        servletRequest.isSecure()))
                .body(AccountResponse.of(result.getAccount()));
    }
}
