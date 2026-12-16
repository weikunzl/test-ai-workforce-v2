package com.tw.auction.authentication.session;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import javax.persistence.EntityManager;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 任务 1.3（L2，H2）：会话落库。主键是 Cookie 令牌的 SHA-256 十六进制摘要，不是令牌本身。
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class LoginSessionRepositoryTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-14T00:00:00Z");
    private static final Instant EXPIRES_AT = Instant.parse("2026-12-14T12:00:00Z");

    @Autowired
    private LoginSessionRepository loginSessionRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void test_findsSession_whenLookedUpBySha256DigestOfToken() throws NoSuchAlgorithmException {
        String token = token();
        String digest = sha256Hex(token);
        loginSessionRepository.saveAndFlush(
                new LoginSession(digest, "account-1", false, CREATED_AT, CREATED_AT, EXPIRES_AT));
        entityManager.clear();

        assertTrue(loginSessionRepository.findById(digest).isPresent());
    }

    @Test
    void test_findsNoSession_whenLookedUpByRawToken() throws NoSuchAlgorithmException {
        String token = token();
        String digest = sha256Hex(token);
        loginSessionRepository.saveAndFlush(
                new LoginSession(digest, "account-1", false, CREATED_AT, CREATED_AT, EXPIRES_AT));
        entityManager.clear();

        assertFalse(loginSessionRepository.findById(token).isPresent());
    }

    private static String token() {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));
    }

    private static String sha256Hex(String value) throws NoSuchAlgorithmException {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder(digest.length * 2);
        for (byte element : digest) {
            hex.append(String.format("%02x", element));
        }
        return hex.toString();
    }
}
