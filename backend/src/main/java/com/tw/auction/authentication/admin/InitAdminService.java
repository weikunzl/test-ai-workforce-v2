package com.tw.auction.authentication.admin;

import com.tw.auction.authentication.EmailNormalizer;
import com.tw.auction.authentication.PasswordPolicy;
import com.tw.auction.authentication.account.UserAccount;
import com.tw.auction.authentication.account.UserAccountRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

/**
 * 首个系统管理员的一次性初始化（design D-9）。
 * 在同一个事务里先 {@code SELECT id FROM admin_init_lock WHERE id = 1 FOR UPDATE} 把单行锁拿住，再检查
 * 「不存在启用的系统管理员」，再插入：两个实例同时执行时只有一个能成功，这是 admin_init_lock 存在的唯一理由。
 * 密码只在哈希计算时用到一次，库里存的是 BCrypt 哈希；任何拒绝都不写入任何行。
 */
@Slf4j
@Service
public class InitAdminService {

    /** 与 user_account.display_name 列宽一致。 */
    public static final int DISPLAY_NAME_MAX_LENGTH = 100;

    private static final String LOCK_QUERY = "SELECT id FROM admin_init_lock WHERE id = 1 FOR UPDATE";

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    @PersistenceContext
    private EntityManager entityManager;

    public InitAdminService(UserAccountRepository userAccountRepository, PasswordEncoder passwordEncoder,
                            Clock clock) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    /**
     * 执行一次初始化。
     *
     * @return 刚建立的系统管理员账号
     * @throws InitAdminRejectedException 五条拒绝原因之一，此时库里没有新增任何行
     */
    @Transactional
    public UserAccount initialize(InitAdminInput input) {
        rejectIfIncomplete(input);
        String displayName = validatedDisplayName(input);
        String email = validatedEmail(input);
        validatedPassword(input);
        // 哈希放在拿锁之前算：BCrypt 要花上百毫秒，不该让另一个实例在行锁上等这么久
        String passwordHash = passwordEncoder.encode(input.getPassword());

        lockInit();
        if (userAccountRepository.existsByEnabledTrueAndSystemAdminTrue()) {
            throw new InitAdminRejectedException(InitAdminRejectedException.Reason.ALREADY_INITIALIZED);
        }
        if (userAccountRepository.findByEmail(email).isPresent()) {
            throw new InitAdminRejectedException(InitAdminRejectedException.Reason.EMAIL_TAKEN);
        }
        UserAccount admin = userAccountRepository.save(
                UserAccount.register(newId(), email, displayName, passwordHash, true, clock.instant()));
        log.info("已创建系统管理员 accountId={} email={}", admin.getId(), admin.getEmail());
        return admin;
    }

    /** 现在能不能执行初始化：没有启用的系统管理员才行。只读检查，不加锁，给调用方提前判断用。 */
    @Transactional(readOnly = true)
    public boolean enabledSystemAdminExists() {
        return userAccountRepository.existsByEnabledTrueAndSystemAdminTrue();
    }

    private void lockInit() {
        List<?> locked = entityManager.createNativeQuery(LOCK_QUERY).getResultList();
        if (locked.isEmpty()) {
            throw new IllegalStateException("admin_init_lock 缺少 id = 1 的行，无法加锁");
        }
    }

    /** 四行输入缺任何一行（null 或空白）都是「输入不完整」，先于其他规则判断。 */
    private static void rejectIfIncomplete(InitAdminInput input) {
        if (isBlank(input.getDisplayName()) || isBlank(input.getEmail()) || isBlank(input.getPassword())
                || isBlank(input.getConfirmPassword())) {
            throw new InitAdminRejectedException(InitAdminRejectedException.Reason.INVALID_INPUT);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static String validatedDisplayName(InitAdminInput input) {
        String displayName = input.getDisplayName().trim();
        if (displayName.length() > DISPLAY_NAME_MAX_LENGTH) {
            throw new InitAdminRejectedException(InitAdminRejectedException.Reason.INVALID_INPUT);
        }
        return displayName;
    }

    private static String validatedEmail(InitAdminInput input) {
        String email;
        try {
            email = EmailNormalizer.normalize(input.getEmail());
        } catch (IllegalArgumentException e) {
            throw new InitAdminRejectedException(InitAdminRejectedException.Reason.INVALID_INPUT);
        }
        return email;
    }

    private static void validatedPassword(InitAdminInput input) {
        if (!PasswordPolicy.accepts(input.getPassword())) {
            throw new InitAdminRejectedException(InitAdminRejectedException.Reason.PASSWORD_REJECTED);
        }
        if (!input.getPassword().equals(input.getConfirmPassword())) {
            throw new InitAdminRejectedException(InitAdminRejectedException.Reason.PASSWORD_MISMATCH);
        }
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
