package com.tw.auction.authentication;

import com.tw.auction.authentication.account.UserAccount;
import com.tw.auction.authentication.account.UserAccountRepository;
import com.tw.auction.authentication.session.LoginSessionRepository;
import com.tw.auction.authentication.session.SessionTokens;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 任务 2.2（L2，Spring + H2）：登录服务接上真实的 BCrypt 与仓储。
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class LoginServiceIntegrationTest {

    private static final String EMAIL = "acc@x.com";

    private static final String PASSWORD = "Abc12345";

    private static final int BCRYPT_HASH_LENGTH = 60;

    @Autowired
    private LoginService loginService;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private LoginSessionRepository loginSessionRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private Clock clock;

    @BeforeEach
    void givenAccount() {
        userAccountRepository.saveAndFlush(
                UserAccount.register("account-1", EMAIL, "阮文A", passwordEncoder.encode(PASSWORD), false,
                        clock.instant()));
    }

    @Test
    void test_storesHashInsteadOfPassword_whenAccountIsSaved() {
        UserAccount stored = userAccountRepository.findByEmail(EMAIL).orElseThrow(AssertionError::new);

        assertNotEquals(PASSWORD, stored.getPasswordHash());
        assertFalse(stored.getPasswordHash().contains(PASSWORD));
        assertEquals(BCRYPT_HASH_LENGTH, stored.getPasswordHash().length());
    }

    @Test
    void test_opensSession_whenPasswordMatchesStoredHash() {
        LoginResult result = loginService.login(EMAIL, PASSWORD, false);

        assertTrue(loginSessionRepository.existsById(SessionTokens.digest(result.getToken())));
    }

    @Test
    void test_opensNoSession_whenPasswordDoesNotMatchStoredHash() {
        assertThrows(InvalidCredentialsException.class, () -> loginService.login(EMAIL, "Wrong1234", false));

        assertEquals(0, loginSessionRepository.count());
    }

    @Test
    void test_opensNoSession_whenNoAccountHasTheEmail() {
        assertThrows(InvalidCredentialsException.class, () -> loginService.login("nobody@x.com", PASSWORD, false));

        assertEquals(0, loginSessionRepository.count());
    }

    @Test
    void test_opensNoSession_whenAccountIsDisabled() {
        userAccountRepository.findByEmail(EMAIL).orElseThrow(AssertionError::new).disable();

        assertThrows(InvalidCredentialsException.class, () -> loginService.login(EMAIL, PASSWORD, false));

        assertEquals(0, loginSessionRepository.count());
    }
}
