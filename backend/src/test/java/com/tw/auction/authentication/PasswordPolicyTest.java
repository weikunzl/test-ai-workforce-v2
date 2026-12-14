package com.tw.auction.authentication;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 任务 1.2：密码规则（规格「密码规则」）。8 至 64 个字符，至少 1 个大写字母、1 个小写字母、1 个数字，不含空白。纯单元测试（L1）。
 */
class PasswordPolicyTest {

    @ParameterizedTest(name = "[{index}] {0}")
    @MethodSource("passwordsMeetingEveryRule")
    void test_accepts_whenPasswordMeetsEveryRule(String password) {
        assertTrue(PasswordPolicy.accepts(password));
    }

    @ParameterizedTest(name = "[{index}] {0}")
    @MethodSource("passwordsBreakingAnyRule")
    void test_rejects_whenPasswordBreaksAnyRule(String password) {
        assertFalse(PasswordPolicy.accepts(password));
    }

    static Stream<String> passwordsMeetingEveryRule() {
        return Stream.of(
                "Abcd1234",
                "aB3cD5eF7gH9jK",
                "Ab1" + repeat('!', 61));
    }

    static Stream<Arguments> passwordsBreakingAnyRule() {
        return Stream.of(
                Arguments.of("abc"),
                Arguments.of("abcdefgh1234"),
                Arguments.of("ABCDEFGH1234"),
                Arguments.of("Abcdefghijk"),
                Arguments.of("Abcd 1234"),
                Arguments.of("Abcd123"),
                Arguments.of("Abcd1234" + repeat('x', 57)),
                Arguments.of("Abcd1234\t"),
                Arguments.of(""),
                Arguments.of((String) null));
    }

    private static String repeat(char character, int count) {
        return new String(new char[count]).replace('\0', character);
    }
}
