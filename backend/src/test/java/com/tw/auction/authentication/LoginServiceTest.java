package com.tw.auction.authentication;

import com.tw.auction.authentication.account.UserAccount;
import com.tw.auction.authentication.account.UserAccountRepository;
import com.tw.auction.authentication.session.LoginSession;
import com.tw.auction.authentication.session.SessionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 任务 2.2（L1）：登录服务的判定逻辑，仓储、编码器、会话服务全部用替身。
 * 邮箱不存在时也必须对一个固定的哑哈希做一次校验（计数的替身编码器），避免用响应时间判断邮箱是否存在。
 */
@ExtendWith(MockitoExtension.class)
class LoginServiceTest {

    private static final String EMAIL = "acc@x.com";

    private static final String PASSWORD = "Abc12345";

    private static final String PASSWORD_HASH = "$2a$10$0123456789012345678901u01234567890123456789012345678901";

    private static final Instant CREATED_AT = Instant.parse("2026-12-14T00:00:00Z");

    @Mock
    private UserAccountRepository userAccountRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private SessionService sessionService;

    private LoginService loginService;

    @BeforeEach
    void setUp() {
        loginService = new LoginService(userAccountRepository, passwordEncoder, sessionService);
    }

    @Test
    void test_verifiesDummyHashExactlyOnce_whenEmailDoesNotExist() {
        when(userAccountRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

        assertThrows(InvalidCredentialsException.class, () -> loginService.login(EMAIL, PASSWORD, false));

        verify(passwordEncoder, times(1)).matches(PASSWORD, LoginService.DUMMY_PASSWORD_HASH);
    }

    @Test
    void test_opensSession_whenEmailAndPasswordAreCorrect() {
        UserAccount account = enabledAccount();
        when(userAccountRepository.findByEmail("acc@b.com")).thenReturn(Optional.of(account));
        when(passwordEncoder.matches(PASSWORD, PASSWORD_HASH)).thenReturn(true);
        when(sessionService.start(account.getId(), true)).thenReturn(
                new SessionService.IssuedSession("token", sessionOf(account)));

        LoginResult result = loginService.login("  ACC@B.COM ", PASSWORD, true);

        assertEquals("token", result.getToken());
        assertEquals(account, result.getAccount());
    }

    @Test
    void test_opensNoSession_whenPasswordIsWrong() {
        UserAccount account = enabledAccount();
        when(userAccountRepository.findByEmail(EMAIL)).thenReturn(Optional.of(account));
        when(passwordEncoder.matches("Wrong1234", PASSWORD_HASH)).thenReturn(false);

        assertThrows(InvalidCredentialsException.class, () -> loginService.login(EMAIL, "Wrong1234", false));

        verify(sessionService, never()).start(any(), anyBoolean());
    }

    @Test
    void test_opensNoSession_whenAccountIsDisabled() {
        UserAccount account = enabledAccount();
        account.disable();
        when(userAccountRepository.findByEmail(EMAIL)).thenReturn(Optional.of(account));
        when(passwordEncoder.matches(PASSWORD, PASSWORD_HASH)).thenReturn(true);

        assertThrows(InvalidCredentialsException.class, () -> loginService.login(EMAIL, PASSWORD, false));

        verify(sessionService, never()).start(any(), anyBoolean());
    }

    @Test
    void test_verifiesNoDummyHash_whenAccountExists() {
        UserAccount account = enabledAccount();
        when(userAccountRepository.findByEmail(EMAIL)).thenReturn(Optional.of(account));
        when(passwordEncoder.matches(PASSWORD, PASSWORD_HASH)).thenReturn(true);
        when(sessionService.start(account.getId(), false)).thenReturn(
                new SessionService.IssuedSession("token", sessionOf(account)));

        loginService.login(EMAIL, PASSWORD, false);

        verify(passwordEncoder, times(1)).matches(PASSWORD, PASSWORD_HASH);
        verify(passwordEncoder, never()).matches(PASSWORD, LoginService.DUMMY_PASSWORD_HASH);
    }

    private static UserAccount enabledAccount() {
        return UserAccount.register("account-1", EMAIL, "阮文A", PASSWORD_HASH, false, CREATED_AT);
    }

    private static LoginSession sessionOf(UserAccount account) {
        return new LoginSession("digest", account.getId(), true, CREATED_AT, CREATED_AT, CREATED_AT.plusSeconds(60));
    }
}
