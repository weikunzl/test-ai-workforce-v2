package com.tw.auction.authentication.web;

import com.tw.auction.authentication.LoginResult;
import com.tw.auction.authentication.LoginService;
import com.tw.auction.authentication.account.UserAccountRepository;
import com.tw.auction.authentication.session.SessionService;
import com.tw.auction.configration.error.ErrorCode;
import com.tw.auction.configration.error.ErrorResult;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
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
    private final UserAccountRepository userAccountRepository;

    public AuthController(LoginService loginService, SessionService sessionService,
                          UserAccountRepository userAccountRepository) {
        this.loginService = loginService;
        this.sessionService = sessionService;
        this.userAccountRepository = userAccountRepository;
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

    /** 当前登录人。principal 是 SessionCookieFilter 放进去的账号 id。 */
    @GetMapping(ME_PATH)
    public ResponseEntity<?> me(Authentication authentication) {
        String accountId = (String) authentication.getPrincipal();
        return userAccountRepository.findById(accountId)
                .<ResponseEntity<?>>map(account -> ResponseEntity.ok(AccountResponse.of(account)))
                .orElseGet(() -> unauthenticated());
    }

    /** 登出：有没有会话都 204，并让浏览器丢掉 Cookie；只吊销这一处的会话。 */
    @PostMapping(LOGOUT_PATH)
    public ResponseEntity<Void> logout(@CookieValue(value = SessionCookieFilter.COOKIE_NAME, required = false)
                                               String token,
                                       HttpServletRequest servletRequest) {
        if (token != null) {
            sessionService.revoke(token);
        }
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, SessionCookies.clear(servletRequest.isSecure()))
                .build();
    }

    private static ResponseEntity<ErrorResult> unauthenticated() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new ErrorResult(ErrorCode.UNAUTHENTICATED, UnauthenticatedEntryPoint.MESSAGE));
    }
}
