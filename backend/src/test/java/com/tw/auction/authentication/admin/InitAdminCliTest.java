package com.tw.auction.authentication.admin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 任务 3.2（L1，不起 Spring，design D-13「CLI 输入解析」）：入口判断与管道方式的标准输入解析。
 */
class InitAdminCliTest {

    private static final String PASSWORD = "Abc12345";

    @ParameterizedTest(name = "[{index}] args={0}")
    @MethodSource("invocations")
    void test_recognizesInitAdmin_whenFirstArgumentIsInitAdmin(String[] args) {
        assertTrue(InitAdminCli.isInvocation(args));
    }

    /** 每个元素是一个完整的参数数组：包成单个 Object，JUnit 才不会把 String[] 当成可变参数展开。 */
    static Stream<Arguments> invocations() {
        return Stream.of(
                Arguments.of((Object) new String[]{InitAdminCli.COMMAND}),
                Arguments.of((Object) new String[]{InitAdminCli.COMMAND, "--spring.profiles.active=test"}));
    }

    @ParameterizedTest(name = "[{index}] args={0}")
    @MethodSource("webInvocations")
    void test_doesNotRecognizeInitAdmin_whenFirstArgumentIsSomethingElse(String[] args) {
        assertFalse(InitAdminCli.isInvocation(args));
    }

    static Stream<Arguments> webInvocations() {
        return Stream.of(
                Arguments.of((Object) new String[0]),
                Arguments.of((Object) new String[]{"--server.port=8080"}),
                Arguments.of((Object) new String[]{"init-admin-x"}),
                Arguments.of((Object) new String[]{"--foo", InitAdminCli.COMMAND}));
    }

    @Test
    void test_readsFourLines_whenInputIsPipedWithoutTerminal() throws IOException {
        ByteArrayOutputStream prompts = new ByteArrayOutputStream();
        ByteArrayInputStream stdin = new ByteArrayInputStream(
                ("阮文A\nadmin@x.com\n" + PASSWORD + "\n" + PASSWORD + "\n").getBytes(StandardCharsets.UTF_8));

        InitAdminInput input = InitAdminCli.readInput(stdin, new PrintStream(prompts, true, StandardCharsets.UTF_8));

        assertEquals("阮文A", input.getDisplayName());
        assertEquals("admin@x.com", input.getEmail());
        assertEquals(PASSWORD, input.getPassword());
        assertEquals(PASSWORD, input.getConfirmPassword());
        assertFalse(prompts.toString("UTF-8").contains(PASSWORD));
    }

    @Test
    void test_leavesMissingLinesNull_whenInputEndsEarly() throws IOException {
        ByteArrayInputStream stdin = new ByteArrayInputStream("阮文A\nadmin@x.com\n".getBytes(StandardCharsets.UTF_8));

        InitAdminInput input = InitAdminCli.readInput(stdin, new PrintStream(new ByteArrayOutputStream(), true,
                StandardCharsets.UTF_8));

        assertEquals("阮文A", input.getDisplayName());
        assertEquals("admin@x.com", input.getEmail());
        assertNull(input.getPassword());
        assertNull(input.getConfirmPassword());
    }

    @Test
    void test_returnsEmptyArray_whenNoSpringArgumentsFollowTheCommand() {
        assertArrayEquals(new String[0], InitAdminCli.springArguments(new String[]{InitAdminCli.COMMAND}));
        assertArrayEquals(new String[]{"--spring.profiles.active=test"},
                InitAdminCli.springArguments(new String[]{InitAdminCli.COMMAND, "--spring.profiles.active=test"}));
    }
}
