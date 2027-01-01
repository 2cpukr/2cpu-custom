package com.javaboard.sites.twocpu.spot;

import com.javaboard.config.StorageTimeZone;
import com.javaboard.service.system.JobLabel;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

/**
 * 광고 신청을 오래 두지 않습니다: 돈을 받지 않은 신청은 90일, 받은 신청은 5년(전자상거래법의 대금결제 기록) 뒤에 지우고, 세금계산서를 받을
 * 이메일은 발행하고 90일 뒤에 비웁니다.
 */
@Component
class SpotRetention {

    static final Duration DONE = Duration.ofDays(90);
    static final int PAID_YEARS = 5;

    private final SpotOrderRepository orders;

    SpotRetention(SpotOrderRepository orders) {
        this.orders = orders;
    }

    @JobLabel("배너 광고 신청 기록 정리")
    @Scheduled(cron = "0 45 4 * * *", zone = "${" + StorageTimeZone.PROPERTY + ":Asia/Seoul}")
    @Transactional
    public void run() {
        var now = Instant.now();
        var done = now.minus(DONE);
        orders.deleteUnpaidItemsBefore(done);
        orders.deleteUnpaidBefore(done);
        orders.forgetTaxEmailsBefore(done);
        var old = now.atZone(ZoneOffset.UTC).minusYears(PAID_YEARS).toInstant();
        orders.deletePaidItemsBefore(old);
        orders.deletePaidBefore(old);
    }
}
