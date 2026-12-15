package com.tw.auction.authentication.admin;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * G2 第 7 条（L1）：{@link InitAdminInput} 的字符串表示不能带出密码和确认密码。
 * 类是 Lombok {@code @Value}，默认的 {@code toString()} 会把全部字段拼进去；密码只在参数里出现，不进日志。
 */
class InitAdminInputTest {

    private static final String PASSWORD = "Distinct-Pass-1";
    private static final String CONFIRM_PASSWORD = "Distinct-Pass-2";

    @Test
    void test_keepsPasswordsOutOfToString_whenAllFieldsAreGiven() {
        // Arrange
        InitAdminInput input = InitAdminInput.of("阮文A", "admin@x.com", PASSWORD, CONFIRM_PASSWORD);
        assertNotNull(input.getPassword());
        assertNotNull(input.getConfirmPassword());

        // Act
        String rendered = input.toString();

        // Assert：两个密码值非空且互不相同，所以「不包含」不可能是空串造成的
        assertFalse(PASSWORD.isEmpty());
        assertFalse(CONFIRM_PASSWORD.isEmpty());
        assertFalse(rendered.contains(PASSWORD), "toString() must not contain the password");
        assertFalse(rendered.contains(CONFIRM_PASSWORD), "toString() must not contain the confirmation password");
    }

    @Test
    void test_keepsPasswordsOutOfToString_whenPasswordLinesAreMissing() {
        // Arrange：CLI 在输入提前结束时两个密码都是 null
        InitAdminInput input = InitAdminInput.of("阮文A", "admin@x.com", null, null);

        // Act
        String rendered = input.toString();

        // Assert：不抛异常，也不出现密码字面量
        assertFalse(rendered.contains(PASSWORD));
        assertFalse(rendered.contains(CONFIRM_PASSWORD));
    }
}
