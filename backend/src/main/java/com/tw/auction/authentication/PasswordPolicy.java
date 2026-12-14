package com.tw.auction.authentication;

/**
 * 密码规则（规格「密码规则」）：8 至 64 个字符，至少 1 个大写字母、1 个小写字母、1 个数字，不含空白字符。
 * 大写、小写、数字按 ASCII 字母与数字判定；其余字符（含符号）不限制。
 */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 64;

    private PasswordPolicy() {
    }

    public static boolean accepts(String password) {
        if (password == null || password.length() < MIN_LENGTH || password.length() > MAX_LENGTH) {
            return false;
        }
        boolean hasUppercase = false;
        boolean hasLowercase = false;
        boolean hasDigit = false;
        for (int i = 0; i < password.length(); i++) {
            char character = password.charAt(i);
            if (Character.isWhitespace(character) || Character.isSpaceChar(character)) {
                return false;
            }
            hasUppercase |= character >= 'A' && character <= 'Z';
            hasLowercase |= character >= 'a' && character <= 'z';
            hasDigit |= character >= '0' && character <= '9';
        }
        return hasUppercase && hasLowercase && hasDigit;
    }
}
