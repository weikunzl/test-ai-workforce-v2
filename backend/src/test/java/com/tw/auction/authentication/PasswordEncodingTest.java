package com.tw.auction.authentication;

import com.tw.auction.authentication.config.AuthenticationConfig;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * 任务 2.2（L1）：密码哈希。BCrypt 自带随机盐，同一密码两次哈希结果不同；输出固定 60 个字符，无 {bcrypt} 前缀（design D-7）。
 */
class PasswordEncodingTest {

    private static final String PASSWORD = "Abc12345";

    private static final int BCRYPT_HASH_LENGTH = 60;

    private final PasswordEncoder passwordEncoder = new AuthenticationConfig().passwordEncoder();

    @Test
    void test_producesDifferentHashes_whenSamePasswordIsHashedTwice() {
        String first = passwordEncoder.encode(PASSWORD);
        String second = passwordEncoder.encode(PASSWORD);

        assertNotEquals(first, second);
    }

    @Test
    void test_producesSixtyCharacterHash_whenPasswordIsHashed() {
        String hash = passwordEncoder.encode(PASSWORD);

        assertEquals(BCRYPT_HASH_LENGTH, hash.length());
    }
}
