package com.tw.auction.authentication;

import com.tw.auction.authentication.account.UserAccount;
import com.tw.auction.authentication.account.UserAccountRepository;
import com.tw.auction.authentication.session.SessionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * 邮箱密码登录（design D-6、D-7）。邮箱不存在、密码错误、账号已停用三种情况走同一个异常，对外不可区分；
 * 邮箱不存在时也对一个固定的哑哈希做一次同样代价的校验，避免用响应时间判断邮箱是否存在。
 * 登录失败不锁定账号，不在任何地方记录密码。
 */
@Slf4j
@Service
public class LoginService {

    /** 对一个随机 UUID 做 BCrypt(10) 的结果，原文不存在于任何地方；邮箱不存在时拿它做一次假校验。 */
    static final String DUMMY_PASSWORD_HASH =
            "$2a$10$qqfzWz0B6BtubiJqi24BHuxwhgLJs9rkrIOdhRm5aVESIVolD39De";

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessionService;

    public LoginService(UserAccountRepository userAccountRepository, PasswordEncoder passwordEncoder,
                        SessionService sessionService) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.sessionService = sessionService;
    }

    @Transactional
    public LoginResult login(String email, String password, boolean keepLogin) {
        String normalizedEmail = EmailNormalizer.normalize(email);
        Optional<UserAccount> account = userAccountRepository.findByEmail(normalizedEmail);
        if (!account.isPresent()) {
            passwordEncoder.matches(password, DUMMY_PASSWORD_HASH);
            reject(normalizedEmail, "account_not_found");
        }
        if (!passwordEncoder.matches(password, account.get().getPasswordHash())) {
            reject(normalizedEmail, "wrong_password");
        }
        if (!account.get().isEnabled()) {
            reject(normalizedEmail, "account_disabled");
        }
        SessionService.IssuedSession issued = sessionService.start(account.get().getId(), keepLogin);
        log.info("登录成功 accountId={}", account.get().getId());
        return new LoginResult(account.get(), issued.getToken());
    }

    private static void reject(String email, String reason) {
        log.warn("登录失败 email={} reason={}", email, reason);
        throw new InvalidCredentialsException();
    }
}
