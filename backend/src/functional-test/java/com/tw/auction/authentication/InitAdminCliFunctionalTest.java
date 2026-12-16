package com.tw.auction.authentication;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.tw.auction.authentication.admin.InitAdminCli;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;
import org.springframework.web.context.WebApplicationContext;
import springfox.documentation.spring.web.plugins.Docket;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 任务 3.2（L3，design D-9）：命令行入口 {@code init-admin}。进程内以 {@code WebApplicationType.NONE} 启动应用、
 * 喂入标准输入，检查退出码、标准输出 / 标准错误与日志。NONE 方式的上下文与功能测试的 Web 上下文连同一个 H2，
 * 所以这里建出的账号会直接影响登录接口。
 * <p>
 * 「Web 方式启动不受影响」在这里的验证方式：本类（以及全部功能测试）的受管上下文就是 {@code App} 以 Servlet 方式启动
 * 的 Web 上下文，{@link #test_loadsSwaggerConfig_whenApplicationStartsAsWebApplication()} 在它上面确认
 * {@code SwaggerConfig} 的 Web 条件没有把 Swagger 关掉。不在进程内再起一个 {@code SpringApplication.run(App.class)}：
 * 功能测试的类都在类路径上，普通（非测试托管）上下文会把它们当组件扫进来（{@code ErrorHandlingFunctionalTest} 里
 * 嵌套的测试控制器被注册两次，启动时报 Ambiguous mapping；{@code FunctionalTestBase} 的 MutableClock 配置也会被扫进去），
 * 这样的进程内启动既起不来、也代表不了生产路径。真实制品的 Web 方式启动放在 L6 冒烟（{@code init-admin-smoke.log}）。
 */
class InitAdminCliFunctionalTest extends FunctionalTestBase {

    private static final String ADMIN_EMAIL = "admin@x.com";

    private static final String ADMIN_NAME = "阮文A";

    private static final String PASSWORD = "Abc12345";

    private static final String SUCCESS_LINE = "已创建系统管理员 " + ADMIN_EMAIL;

    /** CLI 的上下文是另起的 SpringApplication，测试的 @ActiveProfiles 管不到它，所以要像真实命令行那样显式带上 profile。 */
    private static final String TEST_PROFILE_ARGUMENT = "--spring.profiles.active=test";

    private static final String[] CLI_ARGS = {InitAdminCli.COMMAND, TEST_PROFILE_ARGUMENT};

    @Autowired
    private ApplicationContext webApplicationContext;

    private PrintStream originalOut;

    private PrintStream originalErr;

    private final ByteArrayOutputStream stdout = new ByteArrayOutputStream();

    private final ByteArrayOutputStream stderr = new ByteArrayOutputStream();

    private final ListAppender<ILoggingEvent> logAppender = new ListAppender<>();

    private Logger applicationLogger;

    private Level previousLevel;

    @BeforeEach
    void captureProcessStreams() {
        originalOut = System.out;
        originalErr = System.err;
        System.setOut(stdoutStream());
        System.setErr(stderrStream());
    }

    private void attachLogAppender() {
        applicationLogger = (Logger) LoggerFactory.getLogger("com.tw.auction");
        previousLevel = applicationLogger.getLevel();
        applicationLogger.setLevel(Level.INFO);
        logAppender.start();
        applicationLogger.addAppender(logAppender);
    }

    @AfterEach
    void restoreProcessStreams() {
        System.setOut(originalOut);
        System.setErr(originalErr);
        if (applicationLogger != null) {
            applicationLogger.detachAppender(logAppender);
            applicationLogger.setLevel(previousLevel);
        }
    }

    @Test
    void test_exits0_whenNoSystemAdminExists() {
        int exitCode = InitAdminCli.run(CLI_ARGS, validInput(), stdoutStream(), stderrStream());

        assertEquals(InitAdminCli.EXIT_OK, exitCode);
    }

    @Test
    void test_exits2_whenSystemAdminAlreadyExists() {
        InitAdminCli.run(CLI_ARGS, validInput(), stdoutStream(), stderrStream());

        int exitCode = InitAdminCli.run(CLI_ARGS, validInput(), stdoutStream(), stderrStream());

        assertEquals(InitAdminCli.EXIT_REJECTED, exitCode);
        assertEquals(1, rowCount("user_account"));
    }

    @Test
    void test_printsNoPasswordOnStdoutAndStderr_whenCliSucceeds() {
        InitAdminCli.run(CLI_ARGS, validInput(), stdoutStream(), stderrStream());

        String out = captured(stdout);
        String err = captured(stderr);
        assertTrue(out.contains(SUCCESS_LINE), "标准输出里没有成功提示，实际输出：" + out);
        assertFalse(out.contains(PASSWORD));
        assertFalse(err.contains(PASSWORD));
    }

    @Test
    void test_printsNoPasswordOnStdoutAndStderr_whenCliIsRejected() {
        InitAdminCli.run(CLI_ARGS, validInput(), stdoutStream(), stderrStream());

        String err = captured(stderr);
        String out = captured(stdout);
        InitAdminCli.run(CLI_ARGS, stream(input(ADMIN_NAME, ADMIN_EMAIL, PASSWORD, "Xyz56789")), stdoutStream(),
                stderrStream());

        assertTrue(captured(stderr).length() > err.length(), "第二次执行没有在标准错误里打印任何内容");
        assertFalse(captured(stdout).substring(out.length()).contains(PASSWORD));
        assertFalse(captured(stderr).substring(err.length()).contains(PASSWORD));
    }

    /**
     * 日志 appender 必须在 CLI 的上下文启动之后再挂：Boot 每起一个 SpringApplication 都会接管日志系统，
     * {@code @BeforeEach} 里挂上的 appender 会在 {@link InitAdminCli#start} 期间被重置掉。先起上下文、再挂 appender、
     * 最后执行初始化，收集到的才是初始化这一段的日志。
     */
    @Test
    void test_logsNoPassword_whenCliRuns() {
        try (ConfigurableApplicationContext cliContext = InitAdminCli.start(InitAdminCli.springArguments(CLI_ARGS))) {
            attachLogAppender();

            int exitCode = InitAdminCli.initialize(cliContext, validInput(), stdoutStream(), stderrStream());

            assertEquals(InitAdminCli.EXIT_OK, exitCode);
            List<String> messages = logAppender.list.stream().map(ILoggingEvent::getFormattedMessage)
                    .collect(Collectors.toList());
            assertTrue(messages.stream().anyMatch(message -> message.contains("已创建系统管理员")),
                    "没有收集到初始化期间的日志，断言不能成立");
            assertTrue(messages.stream().noneMatch(message -> message.contains(PASSWORD)));
        }
    }

    @ParameterizedTest(name = "[{index}] {1}")
    @MethodSource("rejectedInputs")
    void test_exits2AndWritesNothing_whenCliInputIsRejected(String stdin, String rejection) {
        int exitCode = InitAdminCli.run(CLI_ARGS, stream(stdin), stdoutStream(), stderrStream());

        assertEquals(InitAdminCli.EXIT_REJECTED, exitCode);
        assertEquals(0, rowCount("user_account"));
    }

    static Stream<Arguments> rejectedInputs() {
        return Stream.of(
                Arguments.of(input(ADMIN_NAME, ADMIN_EMAIL, "abc12345", "abc12345"), "weak password"),
                Arguments.of(input(ADMIN_NAME, ADMIN_EMAIL, PASSWORD, "Xyz56789"), "mismatch"),
                Arguments.of(input(ADMIN_NAME, ADMIN_EMAIL, PASSWORD, null), "missing confirmation line"),
                Arguments.of(input("  ", ADMIN_EMAIL, PASSWORD, PASSWORD), "blank name"));
    }

    @Test
    void test_registersNoScheduledTask_whenApplicationStartsForInitAdmin() {
        try (ConfigurableApplicationContext cliContext = InitAdminCli.start(InitAdminCli.springArguments(CLI_ARGS))) {
            assertEquals(0, cliContext.getBeanNamesForType(ScheduledAnnotationBeanPostProcessor.class).length,
                    "init-admin 是一次性进程，只装配 CLI 需要的 bean，不应开启调度");
        }
    }

    @Test
    void test_loadsSwaggerConfig_whenApplicationStartsAsWebApplication() {
        assertTrue(webApplicationContext instanceof WebApplicationContext);
        assertNotNull(webApplicationContext.getBean("api", Docket.class));
    }

    private PrintStream stdoutStream() {
        return new PrintStream(stdout, true, StandardCharsets.UTF_8);
    }

    private PrintStream stderrStream() {
        return new PrintStream(stderr, true, StandardCharsets.UTF_8);
    }

    private static String captured(ByteArrayOutputStream buffer) {
        return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
    }

    private static ByteArrayInputStream validInput() {
        return stream(input(ADMIN_NAME, ADMIN_EMAIL, PASSWORD, PASSWORD));
    }

    private static ByteArrayInputStream stream(String stdin) {
        return new ByteArrayInputStream(stdin.getBytes(StandardCharsets.UTF_8));
    }

    /** 模拟标准输入的四行：姓名、邮箱、密码、确认密码；某一行为 null 表示输入到此为止。 */
    private static String input(String name, String email, String password, String confirmation) {
        String text = name + "\n" + email + "\n";
        if (password == null) {
            return text;
        }
        text += password + "\n";
        if (confirmation == null) {
            return text;
        }
        return text + confirmation + "\n";
    }
}
