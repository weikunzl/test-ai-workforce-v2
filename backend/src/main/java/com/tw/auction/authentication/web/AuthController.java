package com.tw.auction.authentication.web;

import com.tw.auction.configration.error.ErrorCode;
import com.tw.auction.configration.error.ErrorResult;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 登录 / 登出 / 当前用户接口（design D-6）。路径常量同时供安全配置做精确匹配。
 */
@RestController
public class AuthController {

    public static final String LOGIN_PATH = "/api/auth/login";

    public static final String LOGOUT_PATH = "/api/auth/logout";

    public static final String ME_PATH = "/api/auth/me";

    @PostMapping(LOGIN_PATH)
    public ResponseEntity<ErrorResult> login() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ErrorResult(ErrorCode.UNKNOWN, "登录功能尚未实现"));
    }
}
