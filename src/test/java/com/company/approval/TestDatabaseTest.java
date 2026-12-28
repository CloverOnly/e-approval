package com.company.approval;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class TestDatabaseTest {

    @Test
    void 테스트용_이름이_아닌_DB는_거절한다() {
        assertThatThrownBy(() -> TestDatabase.requireTestName("jdbc:postgresql://localhost:5433/approval"))
                .hasMessageContaining("_test로 끝나야");
        assertThatThrownBy(() -> TestDatabase.requireTestName("jdbc:postgresql://localhost:5433/approval?x=_test"))
                .hasMessageContaining("_test로 끝나야");
        assertThatCode(() -> TestDatabase.requireTestName("jdbc:postgresql://localhost:5433/approval_test"))
                .doesNotThrowAnyException();
    }
}
