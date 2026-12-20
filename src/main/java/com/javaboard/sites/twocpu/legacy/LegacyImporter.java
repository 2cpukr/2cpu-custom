package com.javaboard.sites.twocpu.legacy;

import com.javaboard.config.StorageTimeZone;
import com.javaboard.service.audit.AuditRecorder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;

/**
 * 변환 단계({@link LegacyImportStep} 빈들)를 순서대로 돌립니다. {@code report}는 읽기만, {@code import}는 옮기고 끝에
 * 감사 로그 한 줄을 남깁니다. 결과는 로그(표준 출력)로 보입니다.
 */
@LegacyImportComponent
public class LegacyImporter {

    private static final Logger log = LoggerFactory.getLogger(LegacyImporter.class);

    private final List<LegacyImportStep> steps;
    private final LegacySource source;
    private final LegacyIds ids;
    private final JdbcTemplate target;
    private final TransactionTemplate transactions;
    private final LegacyClock clock;
    private final LegacyImportProperties properties;
    private final AuditRecorder audit;

    public LegacyImporter(List<LegacyImportStep> steps, LegacySource source, LegacyIds ids, JdbcTemplate target,
                          PlatformTransactionManager transactionManager, StorageTimeZone storageTimeZone,
                          LegacyImportProperties properties, AuditRecorder audit) {
        this.steps = steps.stream().sorted(Comparator.comparingInt(LegacyImportStep::order)).toList();
        this.source = source;
        this.ids = ids;
        this.target = target;
        this.transactions = new TransactionTemplate(transactionManager);
        this.clock = new LegacyClock(ZoneId.of(properties.timeZone()), storageTimeZone.zone());
        this.properties = properties;
        this.audit = audit;
    }

    /** 옮길 것만 셉니다. */
    public LegacyReport report() {
        var context = context();
        steps.forEach(step -> step.report(context));
        log.info(context.report().describe());
        return context.report();
    }

    /** 옮깁니다. 이미 옮긴 행은 건너뛰므로 중간에 멈췄으면 다시 돌리면 이어서 합니다. */
    public LegacyReport importAll() {
        var context = context();
        for (var step : steps) {
            log.info("옛 2cpu.co.kr 옮기기: {} 시작", step.getClass().getSimpleName());
            step.run(context);
        }
        transactions.executeWithoutResult(status -> audit.recordSystemAction(
                LegacyAuditAction.TWOCPU_LEGACY_IMPORT, null, context.report().summary()));
        log.info(context.report().describe());
        return context.report();
    }

    private LegacyImportContext context() {
        return new LegacyImportContext(source, target, transactions, ids, clock, properties, new LegacyReport());
    }
}
