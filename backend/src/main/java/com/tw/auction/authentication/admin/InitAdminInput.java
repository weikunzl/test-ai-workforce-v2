package com.tw.auction.authentication.admin;

import lombok.Value;

/**
 * 一次初始化操作的输入（design D-9）：姓名、邮箱、密码、确认密码。
 * 密码只在这里以参数形式存在，不进日志、不进启动参数、不进环境变量；任何一行缺失时对应字段为 null。
 */
@Value
public class InitAdminInput {

    String displayName;
    String email;
    String password;
    String confirmPassword;

    public static InitAdminInput of(String displayName, String email, String password, String confirmPassword) {
        return new InitAdminInput(displayName, email, password, confirmPassword);
    }
}
