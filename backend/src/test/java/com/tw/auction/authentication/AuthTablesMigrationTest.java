package com.tw.auction.authentication;

import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.changelog.ChangeSet;
import liquibase.database.Database;
import liquibase.exception.LiquibaseException;
import liquibase.integration.spring.SpringLiquibase;
import org.h2.Driver;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;
import org.springframework.test.context.ActiveProfiles;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * 任务 1.1：changeset 建起 user_account、login_session、admin_init_lock 三张表、唯一索引与两个索引，
 * 并能按 --rollback 回退。走 H2（L2）。
 */
@SpringBootTest
@ActiveProfiles("test")
class AuthTablesMigrationTest {

    private static final String MASTER_CHANGE_LOG = "classpath:db/changelog/master.xml";
    private static final String ISOLATED_H2_URL =
            "jdbc:h2:mem:auth-rollback-check;MODE=Oracle;DATABASE_TO_UPPER=false";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void test_userAccountTableExists_when_migrationsApplied() {
        assertEquals(Integer.valueOf(1), tableCount("USER_ACCOUNT"));
    }

    @Test
    void test_loginSessionTableExists_when_migrationsApplied() {
        assertEquals(Integer.valueOf(1), tableCount("LOGIN_SESSION"));
    }

    @Test
    void test_adminInitLockTableExists_when_migrationsApplied() {
        assertEquals(Integer.valueOf(1), tableCount("ADMIN_INIT_LOCK"));
    }

    @Test
    void test_emailUniqueIndexExists_when_migrationsApplied() {
        assertEquals(Integer.valueOf(1), indexCount("UK_USER_ACCOUNT_EMAIL"));
    }

    @Test
    void test_accountIdIndexExists_when_migrationsApplied() {
        assertEquals(Integer.valueOf(1), indexCount("IDX_LOGIN_SESSION_ACCOUNT"));
    }

    @Test
    void test_expiresAtIndexExists_when_migrationsApplied() {
        assertEquals(Integer.valueOf(1), indexCount("IDX_LOGIN_SESSION_EXPIRES"));
    }

    @Test
    void test_adminInitLockContainsSingleRow_when_migrationsApplied() {
        Integer rowCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM admin_init_lock", Integer.class);

        assertEquals(Integer.valueOf(1), rowCount);
    }

    @Test
    void test_authTablesAreDropped_whenChangesetRolledBack() throws Exception {
        try (Connection connection = DriverManager.getConnection(ISOLATED_H2_URL, "sa", "")) {
            runOnIsolatedDatabase(AuthTablesMigrationTest::updateThenRollback);

            assertEquals(Integer.valueOf(0), authTableCount(connection));
        }
    }

    /**
     * 执行全部变更集，再按逆序执行每个变更集 --rollback 声明的回退语句。
     * 不走 Liquibase.rollback()：它在 H2 1.4.200（MODE=Oracle;DATABASE_TO_UPPER=false）上会误判记录表不存在而重建，
     * 这里只验证 changeset 自带的回退语句确实可用。
     */
    private static void updateThenRollback(Liquibase liquibase) throws LiquibaseException {
        Database database = liquibase.getDatabase();
        liquibase.update(new Contexts(), new LabelExpression());

        List<ChangeSet> changeSets = new ArrayList<>(liquibase.getDatabaseChangeLog().getChangeSets());
        assertFalse(changeSets.isEmpty(), "master.xml 必须收录到变更集，否则这条测试会空转");
        Collections.reverse(changeSets);
        for (ChangeSet changeSet : changeSets) {
            changeSet.rollback(database);
        }
    }

    private Integer tableCount(String tableName) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE UPPER(TABLE_NAME) = ?",
                Integer.class, tableName);
    }

    private Integer indexCount(String indexName) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.INDEXES WHERE UPPER(INDEX_NAME) = ?",
                Integer.class, indexName);
    }

    private Integer authTableCount(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(
                     "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES "
                             + "WHERE UPPER(TABLE_NAME) IN ('USER_ACCOUNT', 'LOGIN_SESSION', 'ADMIN_INIT_LOCK')")) {
            resultSet.next();
            return resultSet.getInt(1);
        }
    }

    /**
     * 借用 Spring Boot 启动时迁移用的同一个入口（同样的资源加载方式），在一个独立的 H2 库上执行给定动作。
     */
    private void runOnIsolatedDatabase(LiquibaseAction action) throws Exception {
        SpringLiquibase liquibase = new SpringLiquibase() {
            @Override
            protected void performUpdate(Liquibase liquibase) throws LiquibaseException {
                action.run(liquibase);
            }
        };
        liquibase.setDataSource(new SimpleDriverDataSource(new Driver(), ISOLATED_H2_URL, "sa", ""));
        liquibase.setChangeLog(MASTER_CHANGE_LOG);
        liquibase.setResourceLoader(new DefaultResourceLoader());

        liquibase.afterPropertiesSet();
    }

    @FunctionalInterface
    private interface LiquibaseAction {

        void run(Liquibase liquibase) throws LiquibaseException;
    }
}
