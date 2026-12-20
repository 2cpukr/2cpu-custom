package com.javaboard.sites.twocpu.legacy;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 단계들이 함께 쓰는 것: 옛 DB({@code source}), 새 DB({@code target}과 {@code transactions}), 번호 표, 시각 변환, 결과.
 */
public record LegacyImportContext(LegacySource source, JdbcTemplate target, TransactionTemplate transactions,
                                  LegacyIds ids, LegacyClock clock, LegacyImportProperties properties,
                                  LegacyReport report) {
}
