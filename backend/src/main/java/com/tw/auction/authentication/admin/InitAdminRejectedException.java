package com.tw.auction.authentication.admin;

/**
 * 初始化被拒（design D-9 的五条拒绝原因）。消息是可以直接打印给执行人的固定文案，不带任何输入值。
 */
public class InitAdminRejectedException extends RuntimeException {

    public enum Reason {
        ALREADY_INITIALIZED("已有启用的系统管理员"),
        EMAIL_TAKEN("邮箱已被使用"),
        PASSWORD_REJECTED("密码不符合规则：8 至 64 位，含大写字母、小写字母和数字，不含空白字符"),
        PASSWORD_MISMATCH("两次输入的密码不一致"),
        INVALID_INPUT("输入不完整或格式不正确");

        private final String message;

        Reason(String message) {
            this.message = message;
        }

        public String message() {
            return message;
        }
    }

    private final Reason reason;

    public InitAdminRejectedException(Reason reason) {
        super(reason.message());
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }
}
