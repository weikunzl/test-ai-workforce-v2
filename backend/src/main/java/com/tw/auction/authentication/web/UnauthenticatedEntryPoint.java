package com.tw.auction.authentication.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tw.auction.configration.error.ErrorCode;
import com.tw.auction.configration.error.ErrorResult;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 未登录访问受保护路径时返回 401 JSON（design D-6）：不发 WWW-Authenticate，避免触发浏览器原生弹窗。
 * 前端只认 error_code = unauthenticated。
 */
public class UnauthenticatedEntryPoint implements AuthenticationEntryPoint {

    static final String MESSAGE = "请先登录";

    private final ObjectMapper objectMapper;

    public UnauthenticatedEntryPoint(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException e)
            throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), new ErrorResult(ErrorCode.UNAUTHENTICATED, MESSAGE));
    }
}
