package com.tw.auction.authentication.session;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 会话令牌（design D-7）：Cookie 里是 32 字节 SecureRandom 的 base64url（43 字符），
 * 库里主键存它的 SHA-256 十六进制。数据库导出、备份、慢查询日志里拿不到能直接用的凭据。
 */
public final class SessionTokens {

    public static final int TOKEN_BYTE_LENGTH = 32;

    private SessionTokens() {
    }

    public static String generate(SecureRandom random) {
        byte[] bytes = new byte[TOKEN_BYTE_LENGTH];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static String digest(String token) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] hash = sha256.digest(token.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(Character.forDigit((b >> 4) & 0xF, 16));
                hex.append(Character.forDigit(b & 0xF, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }
}
