package com.tw.auction.authentication;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

import java.util.ArrayList;
import java.util.List;

/**
 * 在应用上下文刷新之前把根日志与 org.springframework 的级别提到 INFO 并挂上内存 appender，
 * 收集启动期间（Bean 创建、自动配置）的全部日志，供「启动日志里没有 Using generated security password」
 * 这类断言使用（任务 2.1）。测试配置把根级别和 org.springframework 都设成了 ERROR，不提级别的话
 * Boot 的自动配置日志根本不会产生，这条断言会因为没有日志而恒真。
 */
public class StartupLogCapture implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    private static final String[] CAPTURED_LOGGERS = {Logger.ROOT_LOGGER_NAME, "org.springframework"};

    private static final ListAppender<ILoggingEvent> APPENDER = new ListAppender<>();

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        LoggerContext loggerContext = (LoggerContext) LoggerFactory.getILoggerFactory();
        for (String loggerName : CAPTURED_LOGGERS) {
            loggerContext.getLogger(loggerName).setLevel(Level.INFO);
        }
        APPENDER.start();
        loggerContext.getLogger(Logger.ROOT_LOGGER_NAME).addAppender(APPENDER);
    }

    public static List<ILoggingEvent> events() {
        return new ArrayList<>(APPENDER.list);
    }
}
