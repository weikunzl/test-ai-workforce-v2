package com.tw.auction.authentication;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 任务 1.2：邮箱规范化——去首尾空白、转小写；规范化后超过 254 个字符被拒。纯单元测试（L1）。
 */
class EmailNormalizerTest {

    private static final String DOMAIN_SUFFIX = "@x.com";

    @ParameterizedTest(name = "[{index}] \"{0}\" -> {1}")
    @MethodSource("emailsAndNormalizedForms")
    void test_normalizes_whenEmailHasSurroundingWhitespaceOrUppercase(String email, String normalized) {
        assertEquals(normalized, EmailNormalizer.normalize(email));
    }

    @Test
    void test_accepts_whenNormalizedEmailIs254Characters() {
        String email = " " + emailOfLength(EmailNormalizer.MAX_LENGTH) + " ";

        assertEquals(emailOfLength(EmailNormalizer.MAX_LENGTH), EmailNormalizer.normalize(email));
    }

    @Test
    void test_rejects_whenNormalizedEmailIsLongerThan254Characters() {
        String email = emailOfLength(EmailNormalizer.MAX_LENGTH + 1);

        assertThrows(IllegalArgumentException.class, () -> EmailNormalizer.normalize(email));
    }

    @ParameterizedTest(name = "[{index}] \"{0}\"")
    @MethodSource("blankEmails")
    void test_rejects_whenEmailIsBlank(String email) {
        assertThrows(IllegalArgumentException.class, () -> EmailNormalizer.normalize(email));
    }

    static Stream<Arguments> emailsAndNormalizedForms() {
        return Stream.of(
                Arguments.of("  A@B.COM ", "a@b.com"),
                Arguments.of("\tAcc@X.com\n", "acc@x.com"),
                Arguments.of("a@b.com", "a@b.com"));
    }

    static Stream<Arguments> blankEmails() {
        return Stream.of(
                Arguments.of((String) null),
                Arguments.of(""),
                Arguments.of("   "));
    }

    /** 全部小写、总长度恰为 length 的邮箱，例如 length = 7 时是 a@x.com。 */
    private static String emailOfLength(int length) {
        return repeat('a', length - DOMAIN_SUFFIX.length()) + DOMAIN_SUFFIX;
    }

    private static String repeat(char character, int count) {
        return new String(new char[count]).replace('\0', character);
    }
}
