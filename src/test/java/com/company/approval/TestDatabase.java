package com.company.approval;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * 테스트가 쓸 DB를 고른다. 실제 DB에서 돌면 접수 권한이 지워지고 테스트 계정이 쌓이므로 이름이 _test인 DB만 허용한다.
 * 테스트 프로세스 여러 개가 같은 DB를 쓰면 서로의 접수 권한을 지우므로, 프로세스마다 approval_test_1, _2처럼 따로 쓴다.
 */
final class TestDatabase {

    private static final int MAX_SLOTS = 9;
    private static final long LOCK_GROUP = 20261227L;

    private static Connection claim;   // 테스트 프로세스가 끝날 때까지 열어 두어 다른 프로세스가 같은 DB를 고르지 못하게 한다
    private static String url;

    private TestDatabase() {
    }

    static synchronized String url() {
        if (url == null) {
            url = claimSlot(System.getenv("TEST_DB_URL"));
        }
        return url;
    }

    static void requireTestName(String url) {
        if (!url.matches("jdbc:postgresql://[^/]+/[a-z_]+_test")) {
            throw new IllegalStateException("TEST_DB_URL의 DB 이름은 approval_test처럼 _test로 끝나야 합니다. "
                    + "실제로 쓰는 DB에서는 테스트를 실행하지 않습니다.");
        }
    }

    private static String claimSlot(String base) {
        requireTestName(base);
        String name = base.substring(base.lastIndexOf('/') + 1);
        try {
            claim = DriverManager.getConnection(base, "approval", System.getenv("TEST_DB_PASSWORD"));
            try (Statement statement = claim.createStatement()) {
                for (int slot = 1; slot <= MAX_SLOTS; slot++) {
                    if (isTrue(statement, "SELECT pg_try_advisory_lock(" + (LOCK_GROUP + slot) + ")")) {
                        String database = name + "_" + slot;
                        if (!isTrue(statement, "SELECT EXISTS (SELECT 1 FROM pg_database WHERE datname = '" + database + "')")) {
                            statement.execute("CREATE DATABASE " + database + " TEMPLATE template0 ENCODING 'UTF8'");
                        }
                        return base + "_" + slot;
                    }
                }
            }
            throw new IllegalStateException("비어 있는 테스트 DB가 없습니다. 실행 중인 다른 테스트가 끝난 뒤 다시 해주세요.");
        } catch (SQLException e) {
            throw new IllegalStateException("테스트 DB를 준비하지 못했습니다.", e);
        }
    }

    private static boolean isTrue(Statement statement, String sql) throws SQLException {
        try (ResultSet result = statement.executeQuery(sql)) {
            return result.next() && result.getBoolean(1);
        }
    }
}
