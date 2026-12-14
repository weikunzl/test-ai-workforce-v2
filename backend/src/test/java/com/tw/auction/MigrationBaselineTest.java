package com.tw.auction;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 迁移基线冒烟测试（任务 0.5）：应用上下文能在 H2 上完成迁移后启动。
 */
@SpringBootTest
@ActiveProfiles("test")
class MigrationBaselineTest {

    private static final String LIQUIBASE_CHANGE_LOG_TABLE = "DATABASECHANGELOG";

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void test_contextLoads_when_migrationsApplied() {
        assertNotNull(applicationContext.getBean(DataSource.class));
    }

    @Test
    void test_liquibaseChangeLogTableExists_when_migrationsApplied() {
        Integer tableCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE UPPER(TABLE_NAME) = ?",
                Integer.class, LIQUIBASE_CHANGE_LOG_TABLE);

        assertEquals(Integer.valueOf(1), tableCount);
    }
}
