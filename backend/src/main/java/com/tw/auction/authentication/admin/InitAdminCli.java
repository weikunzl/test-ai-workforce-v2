package com.tw.auction.authentication.admin;

import com.tw.auction.App;
import com.tw.auction.authentication.account.UserAccount;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.Banner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.BufferedReader;
import java.io.Console;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * 命令行入口 {@code java -jar <制品>.jar init-admin [...Spring 参数]}（design D-9）。
 * 以非 Web 上下文启动应用（迁移也在这一步执行），从标准输入读 4 行：姓名、邮箱、密码、确认密码；
 * 有终端时密码行走 {@link Console#readPassword}，不回显。两种结果都不输出密码：成功一行「已创建系统管理员 <邮箱>」，
 * 拒绝时打印原因。密码不通过启动参数、环境变量或文件传递。
 * 退出码：0 成功；2 拒绝（规格里的五条原因）；1 应用起不来或初始化过程中出了意外——
 * design D-9 只定义了 0 和 2，1 是这里的补充：没有它，启动失败时 JVM 会以未捕获异常退出（同样是 1），只是没有一句给人看的提示。
 */
@Slf4j
public final class InitAdminCli {

    public static final String COMMAND = "init-admin";

    public static final int EXIT_OK = 0;

    public static final int EXIT_REJECTED = 2;

    public static final int EXIT_FAILED = 1;

    static final String SUCCESS_PREFIX = "已创建系统管理员 ";

    static final String REJECTED_PREFIX = "初始化被拒绝：";

    static final String FAILED_MESSAGE = "初始化失败：应用无法启动或初始化过程出错，请查看日志";

    private InitAdminCli() {
    }

    /** 第一个参数是不是 {@value #COMMAND}；不是就走原来的 Web 启动。 */
    public static boolean isInvocation(String[] args) {
        return args.length > 0 && COMMAND.equals(args[0]);
    }

    /** 命令之后的参数原样交给 Spring（例如 {@code --spring.profiles.active=...}）。 */
    public static String[] springArguments(String[] args) {
        return Arrays.copyOfRange(args, 1, args.length);
    }

    public static int run(String[] args) {
        return run(args, System.in, System.out, System.err);
    }

    public static int run(String[] args, InputStream stdin, PrintStream out, PrintStream err) {
        ConfigurableApplicationContext context;
        try {
            context = start(springArguments(args));
        } catch (RuntimeException e) {
            log.error("init-admin 启动失败", e);
            err.println(FAILED_MESSAGE);
            return EXIT_FAILED;
        }
        try (ConfigurableApplicationContext ignored = context) {
            return initialize(context, stdin, out, err);
        }
    }

    /**
     * 非 Web 方式启动：Web 层（MVC、Security 过滤链、Swagger、定时任务）不装配，迁移在这一步执行，
     * 不打印 banner 和启动信息。返回的上下文由调用方关闭。
     */
    public static ConfigurableApplicationContext start(String[] springArguments) {
        return new SpringApplicationBuilder(App.class)
                .web(WebApplicationType.NONE)
                .bannerMode(Banner.Mode.OFF)
                .logStartupInfo(false)
                .run(springArguments);
    }

    /**
     * 在 {@link #start} 启动好的上下文上执行一次初始化：读输入、调 {@link InitAdminService}、打印结果并返回退出码。
     * 与 {@link #run} 拆开是为了能在上下文启动之后、初始化之前插入观察点（进程内测试在两步之间挂日志 appender：
     * Boot 每次启动都会接管日志系统，启动之前挂上的会被重置掉）。
     */
    public static int initialize(ConfigurableApplicationContext context, InputStream stdin, PrintStream out,
                                 PrintStream err) {
        InitAdminInput input;
        try {
            input = readInput(stdin, out);
        } catch (IOException e) {
            log.error("init-admin 读取标准输入失败", e);
            err.println(FAILED_MESSAGE);
            return EXIT_FAILED;
        }
        try {
            UserAccount admin = context.getBean(InitAdminService.class).initialize(input);
            out.println(SUCCESS_PREFIX + admin.getEmail());
            return EXIT_OK;
        } catch (InitAdminRejectedException e) {
            log.warn("初始化被拒绝 reason={}", e.getReason());
            err.println(REJECTED_PREFIX + e.getMessage());
            return EXIT_REJECTED;
        } catch (RuntimeException e) {
            log.error("init-admin 初始化失败", e);
            err.println(FAILED_MESSAGE);
            return EXIT_FAILED;
        }
    }

    /**
     * 读四行输入。有终端时走 {@link Console}（密码不回显）；没有终端（管道、重定向）时从标准输入按 UTF-8 读，
     * 提示语写到 {@code out}，输入提前结束的行为 null。
     */
    static InitAdminInput readInput(InputStream stdin, PrintStream out) throws IOException {
        Console console = System.console();
        if (console != null) {
            return readFromConsole(console);
        }
        BufferedReader reader = new BufferedReader(new InputStreamReader(stdin, StandardCharsets.UTF_8));
        out.print("姓名：");
        out.flush();
        String displayName = reader.readLine();
        out.print("邮箱：");
        out.flush();
        String email = reader.readLine();
        out.print("密码：");
        out.flush();
        String password = reader.readLine();
        out.print("确认密码：");
        out.flush();
        String confirmPassword = reader.readLine();
        out.println();
        return InitAdminInput.of(displayName, email, password, confirmPassword);
    }

    private static InitAdminInput readFromConsole(Console console) {
        String displayName = console.readLine("%s", "姓名：");
        String email = console.readLine("%s", "邮箱：");
        char[] password = console.readPassword("%s", "密码：");
        char[] confirmPassword = console.readPassword("%s", "确认密码：");
        try {
            return InitAdminInput.of(displayName, email, password == null ? null : new String(password),
                    confirmPassword == null ? null : new String(confirmPassword));
        } finally {
            if (password != null) {
                Arrays.fill(password, '\0');
            }
            if (confirmPassword != null) {
                Arrays.fill(confirmPassword, '\0');
            }
        }
    }
}
