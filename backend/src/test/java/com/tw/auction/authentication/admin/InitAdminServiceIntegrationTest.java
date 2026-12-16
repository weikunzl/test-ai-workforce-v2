package com.tw.auction.authentication.admin;

import com.tw.auction.authentication.account.UserAccount;
import com.tw.auction.authentication.account.UserAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 任务 3.1（L2，Spring + H2，design D-9）：首个系统管理员的一次性初始化。
 * 初始化方法自带事务并真实提交（测试类不加 @Transactional），「再次执行被拒」与「两线程并发」才有意义。
 * 夹具只清 user_account，admin_init_lock 的那一行是加锁的前提，不动。
 */
@SpringBootTest
@ActiveProfiles("test")
class InitAdminServiceIntegrationTest {

    private static final String ADMIN_EMAIL = "admin@x.com";

    private static final String PASSWORD = "Abc12345";

    private static final int BCRYPT_HASH_LENGTH = 60;

    @Autowired
    private InitAdminService initAdminService;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Clock clock;

    @BeforeEach
    void givenNoAccounts() {
        jdbcTemplate.update("DELETE FROM user_account");
    }

    @Test
    void test_createsSingleEnabledSystemAdmin_whenNoSystemAdminExists() {
        initAdminService.initialize(InitAdminInput.of("阮文A", ADMIN_EMAIL, PASSWORD, PASSWORD));

        List<UserAccount> accounts = userAccountRepository.findAll();
        assertEquals(1, accounts.size());
        UserAccount admin = accounts.get(0);
        assertTrue(admin.isEnabled());
        assertTrue(admin.isSystemAdmin());
        assertEquals("阮文A", admin.getDisplayName());
        assertEquals(ADMIN_EMAIL, admin.getEmail());
    }

    @Test
    void test_isRejectedAndKeepsAccount_whenSystemAdminAlreadyExists() {
        UserAccount first = initAdminService.initialize(InitAdminInput.of("阮文A", ADMIN_EMAIL, PASSWORD, PASSWORD));

        assertThrows(InitAdminRejectedException.class, () -> initAdminService.initialize(
                InitAdminInput.of("阮文B", "another@x.com", "Xyz56789", "Xyz56789")));

        List<UserAccount> accounts = userAccountRepository.findAll();
        assertEquals(1, accounts.size());
        assertEquals(first.getId(), accounts.get(0).getId());
        assertEquals("阮文A", accounts.get(0).getDisplayName());
        assertEquals(first.getPasswordHash(), accounts.get(0).getPasswordHash());
    }

    @Test
    void test_succeedsExactlyOnce_whenTwoThreadsInitializeConcurrently() throws Exception {
        CyclicBarrier startLine = new CyclicBarrier(2);
        List<Callable<Boolean>> attempts = List.of(
                attempt("admin-a@x.com", startLine),
                attempt("admin-b@x.com", startLine));
        ExecutorService executor = Executors.newFixedThreadPool(2);
        List<Boolean> outcomes = new ArrayList<>();
        try {
            List<Future<Boolean>> futures = new ArrayList<>();
            for (Callable<Boolean> attempt : attempts) {
                futures.add(executor.submit(attempt));
            }
            for (Future<Boolean> future : futures) {
                outcomes.add(future.get());
            }
        } finally {
            executor.shutdownNow();
        }

        assertEquals(1, outcomes.stream().filter(Boolean::booleanValue).count());
        assertEquals(1, userAccountRepository.count());
    }

    @Test
    void test_isRejectedWithoutWriting_whenEmailIsAlreadyUsed() {
        userAccountRepository.saveAndFlush(
                UserAccount.register("account-1", ADMIN_EMAIL, "阮文B",
                        passwordEncoder.encode(PASSWORD), false, clock.instant()));

        InitAdminRejectedException rejected = assertThrows(InitAdminRejectedException.class,
                () -> initAdminService.initialize(InitAdminInput.of("阮文A", "ADMIN@X.COM", PASSWORD, PASSWORD)));

        assertEquals(InitAdminRejectedException.Reason.EMAIL_TAKEN, rejected.getReason());
        assertEquals(1, userAccountRepository.count());
    }

    @ParameterizedTest(name = "[{index}] password \"{0}\"")
    @ValueSource(strings = {"abc12345", "ABC12345", "Abcdefgh", "Abc1234", "Abc 12345"})
    void test_isRejectedWithoutWriting_whenPasswordViolatesPolicy(String password) {
        InitAdminRejectedException rejected = assertThrows(InitAdminRejectedException.class,
                () -> initAdminService.initialize(InitAdminInput.of("阮文A", ADMIN_EMAIL, password, password)));

        assertEquals(InitAdminRejectedException.Reason.PASSWORD_REJECTED, rejected.getReason());
        assertEquals(0, userAccountRepository.count());
    }

    @Test
    void test_isRejectedWithoutWriting_whenPasswordAndConfirmationDiffer() {
        InitAdminRejectedException rejected = assertThrows(InitAdminRejectedException.class,
                () -> initAdminService.initialize(InitAdminInput.of("阮文A", ADMIN_EMAIL, PASSWORD, "Xyz56789")));

        assertEquals(InitAdminRejectedException.Reason.PASSWORD_MISMATCH, rejected.getReason());
        assertEquals(0, userAccountRepository.count());
    }

    @ParameterizedTest(name = "[{index}] {1}")
    @MethodSource("incompleteInputs")
    void test_isRejectedWithoutWriting_whenInputIsIncomplete(InitAdminInput input, String missingField) {
        InitAdminRejectedException rejected = assertThrows(InitAdminRejectedException.class,
                () -> initAdminService.initialize(input));

        assertEquals(InitAdminRejectedException.Reason.INVALID_INPUT, rejected.getReason());
        assertEquals(0, userAccountRepository.count());
    }

    static Stream<Arguments> incompleteInputs() {
        return Stream.of(
                Arguments.of(InitAdminInput.of(null, ADMIN_EMAIL, PASSWORD, PASSWORD), "no name"),
                Arguments.of(InitAdminInput.of("  ", ADMIN_EMAIL, PASSWORD, PASSWORD), "blank name"),
                Arguments.of(InitAdminInput.of("阮文A", null, PASSWORD, PASSWORD), "no email"),
                Arguments.of(InitAdminInput.of("阮文A", "", PASSWORD, PASSWORD), "empty email"),
                Arguments.of(InitAdminInput.of("阮文A", ADMIN_EMAIL, null, PASSWORD), "no password"),
                Arguments.of(InitAdminInput.of("阮文A", ADMIN_EMAIL, PASSWORD, null), "no confirmation"));
    }

    @Test
    void test_storesHashInsteadOfPassword_whenSystemAdminIsCreated() {
        initAdminService.initialize(InitAdminInput.of("阮文A", ADMIN_EMAIL, PASSWORD, PASSWORD));

        UserAccount admin = userAccountRepository.findByEmail(ADMIN_EMAIL).orElseThrow(AssertionError::new);
        assertNotEquals(PASSWORD, admin.getPasswordHash());
        assertEquals(BCRYPT_HASH_LENGTH, admin.getPasswordHash().length());
        assertTrue(passwordEncoder.matches(PASSWORD, admin.getPasswordHash()));
    }

    private Callable<Boolean> attempt(String email, CyclicBarrier startLine) {
        return () -> {
            startLine.await();
            try {
                initAdminService.initialize(InitAdminInput.of("阮文A", email, PASSWORD, PASSWORD));
                return true;
            } catch (InitAdminRejectedException rejected) {
                assertEquals(InitAdminRejectedException.Reason.ALREADY_INITIALIZED, rejected.getReason());
                return false;
            }
        };
    }
}
