package com.tw.auction.authentication;

import java.util.Locale;

/**
 * 邮箱规范化（design D-7）：去首尾空白并转小写，所有写入账号的邮箱都经过这里，唯一索引建在规范化后的值上。
 */
public final class EmailNormalizer {

    /** 与 user_account.email 列宽一致。 */
    public static final int MAX_LENGTH = 254;

    private EmailNormalizer() {
    }

    /**
     * @throws IllegalArgumentException 邮箱为 null 或空白，或规范化后超过 {@link #MAX_LENGTH} 个字符
     */
    public static String normalize(String email) {
        if (email == null || email.trim().isEmpty()) {
            throw new IllegalArgumentException("邮箱不能为空");
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        if (normalized.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("邮箱长度不能超过 " + MAX_LENGTH + " 个字符");
        }
        return normalized;
    }
}
