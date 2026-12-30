package com.company.approval;

import static org.assertj.core.api.Assertions.assertThat;
import java.sql.DriverManager;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** Run only on a separately provisioned PAPERICO_TEST schema. Never on the ERP/MOA account. */
@EnabledIfEnvironmentVariable(named = "TEST_ORACLE_DB_URL", matches = ".+")
class OracleMigrationTest {
    @Test
    void migrationsCreateAnIndependentErpSchema() throws Exception {
        String url = System.getenv("TEST_ORACLE_DB_URL");
        String password = System.getenv("TEST_ORACLE_DB_PASSWORD");
        if (!url.matches("jdbc:oracle:thin:@//[^/:]+:1523/FREEPDB1")) {
            throw new IllegalStateException("Use a dedicated Oracle test container on port 1523");
        }
        Flyway flyway = Flyway.configure()
                .dataSource(url, "PAPERICO_TEST", password)
                .locations("classpath:db/oracle")
                .cleanDisabled(true)
                .load();
        flyway.migrate();
        flyway.validate();
        try (var conn = DriverManager.getConnection(url, "PAPERICO_TEST", password);
             var statement = conn.createStatement()) {
            try (var rows = statement.executeQuery("SELECT count(*) FROM user_tables WHERE table_name IN ('USERS','DOCUMENTS','EVIDENCES','CARD_TRANSACTIONS','ACCOUNTING_PERIODS')")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getInt(1)).isEqualTo(5);
            }
            try (var rows = statement.executeQuery("SELECT count(*) FROM accounts WHERE kind = 'ACCOUNT'")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getInt(1)).isGreaterThanOrEqualTo(15);
            }
        }
    }
}
