package com.javaboard.sites.twocpu;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/** javaboard와 2cpu의 마이그레이션을 함께 돌리고 엔티티와 맞는지 봅니다(다른 테스트는 Hibernate가 만든 표를 씀). */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:twocpu-migration-test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.session.jdbc.initialize-schema=never"
})
class TwoCpuMigrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void theSiteMigrationsApplyAfterTheCoreAndMatchTheEntities() {
        assertThat(jdbcTemplate.queryForList("select \"version\" from \"flyway_schema_history\" where \"success\" = true"
                + " and \"version\" is not null", String.class)).contains("1", "1000", "1001", "1002", "1003", "1004", "1005");
    }
}
