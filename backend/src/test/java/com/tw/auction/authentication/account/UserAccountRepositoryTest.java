package com.tw.auction.authentication.account;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import javax.persistence.EntityManager;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 任务 1.3（L2，H2）：账号落库。邮箱经同一个 EmailNormalizer 规范化后写入，唯一索引 uk_user_account_email 守住唯一性。
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class UserAccountRepositoryTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-14T00:00:00Z");
    private static final String PASSWORD_HASH = "$2a$10$0123456789012345678901u01234567890123456789012345678901";

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void test_storesNormalizedEmail_whenAccountIsRegistered() {
        userAccountRepository.saveAndFlush(
                UserAccount.register("account-1", "  A@B.COM ", "阮文A", PASSWORD_HASH, false, CREATED_AT));

        UserAccount stored = userAccountRepository.findByEmail("a@b.com").orElseThrow(AssertionError::new);

        assertEquals("a@b.com", stored.getEmail());
    }

    @ParameterizedTest(name = "[{index}] second email \"{0}\"")
    @ValueSource(strings = {"A@b.com", " a@b.com "})
    void test_rejectsSecondAccount_whenEmailDiffersOnlyByCaseOrWhitespace(String secondEmail) {
        userAccountRepository.saveAndFlush(
                UserAccount.register("account-1", "a@b.com", "阮文A", PASSWORD_HASH, false, CREATED_AT));

        assertThrows(DataIntegrityViolationException.class, () -> userAccountRepository.saveAndFlush(
                UserAccount.register("account-2", secondEmail, "阮文B", PASSWORD_HASH, false, CREATED_AT)));
    }

    @Test
    void test_keepsCreatedAt_whenAccountIsReloadedFromDatabase() {
        userAccountRepository.saveAndFlush(
                UserAccount.register("account-1", "a@b.com", "阮文A", PASSWORD_HASH, false, CREATED_AT));
        entityManager.clear();

        UserAccount stored = userAccountRepository.findById("account-1").orElseThrow(AssertionError::new);

        assertEquals(CREATED_AT, stored.getCreatedAt());
    }
}
