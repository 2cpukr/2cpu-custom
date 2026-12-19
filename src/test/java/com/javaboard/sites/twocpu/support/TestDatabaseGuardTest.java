package com.javaboard.sites.twocpu.support;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TestDatabaseGuardTest {

    @Test
    void onlyTheInMemoryH2DatabasePasses() {
        assertThatCode(() -> TestDatabaseGuard.check("jdbc:h2:mem:twocpu-test-1")).doesNotThrowAnyException();
        assertThatThrownBy(() -> TestDatabaseGuard.check("jdbc:postgresql://127.0.0.1:5432/app_db"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> TestDatabaseGuard.check("jdbc:mariadb://127.0.0.1/app_db"))
                .isInstanceOf(IllegalStateException.class);
        // 파일 H2는 테스트가 지울 표를 남겨 둔 DB입니다(javaboard docs/review 02 R01).
        assertThatThrownBy(() -> TestDatabaseGuard.check("jdbc:h2:file:/var/lib/twocpu/data"))
                .isInstanceOf(IllegalStateException.class);
    }
}
