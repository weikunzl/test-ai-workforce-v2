package com.tw.auction.authentication;

import com.tw.auction.authentication.admin.InitAdminCli;
import io.restassured.response.Response;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 任务 3.3（L3，全链路）：先用 {@code init-admin} 命令行造出首个系统管理员，再直接拿刚才输入的邮箱和密码走登录接口，
 * 最后用得到的会话调 {@code me}。命令行的上下文和登录接口所在的 Web 上下文连同一个库，中间没有任何夹具介入，
 * 对应规格场景「系统内没有系统管理员时初始化」的后半句：用 {@code admin@x.com} 和 P0 能登录。
 */
class InitAdminLoginFunctionalTest extends FunctionalTestBase {

    private static final String ADMIN_EMAIL = "admin@x.com";

    private static final String ADMIN_NAME = "阮文A";

    private static final String PASSWORD = "Abc12345";

    /** CLI 的上下文是另起的 SpringApplication，测试的 @ActiveProfiles 管不到它，要像真实命令行那样显式带上 profile。 */
    private static final String[] CLI_ARGS = {InitAdminCli.COMMAND, "--spring.profiles.active=test"};

    @Test
    void test_returns200_whenLoggingInWithTheCredentialsJustInitialized() {
        assertEquals(InitAdminCli.EXIT_OK, runInitAdmin());

        Response response = login(ADMIN_EMAIL, PASSWORD, false);

        assertEquals(200, response.statusCode());
    }

    @Test
    void test_returnsInitializedName_whenMeIsCalledWithTheInitializedAdminsSession() {
        assertEquals(InitAdminCli.EXIT_OK, runInitAdmin());
        Response login = login(ADMIN_EMAIL, PASSWORD, false);

        Response me = getWithSession(ME_PATH, sessionTokenOf(login));

        assertEquals(200, me.statusCode());
        assertEquals(ADMIN_NAME, me.jsonPath().getString("displayName"));
    }

    /** 以管道方式执行一次 init-admin：四行输入，输出丢弃（命令行自身的输出由 InitAdminCliFunctionalTest 检查）。 */
    private int runInitAdmin() {
        String stdin = ADMIN_NAME + "\n" + ADMIN_EMAIL + "\n" + PASSWORD + "\n" + PASSWORD + "\n";
        return InitAdminCli.run(CLI_ARGS, new ByteArrayInputStream(stdin.getBytes(StandardCharsets.UTF_8)),
                discarded(), discarded());
    }

    private static PrintStream discarded() {
        return new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8);
    }
}
