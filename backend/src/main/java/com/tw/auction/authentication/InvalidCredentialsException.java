package com.tw.auction.authentication;

/**
 * 登录被拒：邮箱不存在、密码错误、账号已停用三者在响应上不可区分（规格「登录失败统一提示」）。
 * 故意不继承 Spring Security 的 AuthenticationException：那会被过滤链截住并改写成 unauthenticated。
 */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("邮箱或密码错误");
    }
}
