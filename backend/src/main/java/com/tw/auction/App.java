package com.tw.auction;

import com.tw.auction.authentication.admin.InitAdminCli;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.cloud.client.SpringCloudApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

@EnableFeignClients(basePackages = {"com.tw"})
@SpringCloudApplication
@EnableAutoConfiguration
public class App {

    public static void main(String[] args) {
        if (InitAdminCli.isInvocation(args)) {
            runInitAdmin(args);
            return;
        }
        start(args);
    }

    /** 原来的 Web 启动，行为不变。 */
    static ConfigurableApplicationContext start(String[] args) {
        return SpringApplication.run(App.class, args);
    }

    /**
     * 命令行初始化（design D-9）：提示语按 UTF-8 输出，不依赖运行环境的 locale；
     * 退出码 0 成功、2 拒绝，1 表示应用起不来或初始化过程出了意外（design D-9 只定义了前两个）。
     */
    private static void runInitAdmin(String[] args) {
        PrintStream out = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);
        PrintStream err = new PrintStream(new FileOutputStream(FileDescriptor.err), true, StandardCharsets.UTF_8);
        System.exit(InitAdminCli.run(args, System.in, out, err));
    }
}
