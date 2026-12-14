package com.tw.auction.authentication.web;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 存活检查（design D-10）：固定返回 {"status":"UP"}，不碰数据库，响应里没有任何环境信息。
 */
@RestController
public class LivenessController {

    public static final String PATH = "/api/health/liveness";

    public static final String BODY = "{\"status\":\"UP\"}";

    @GetMapping(PATH)
    public ResponseEntity<String> liveness() {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(BODY);
    }
}
