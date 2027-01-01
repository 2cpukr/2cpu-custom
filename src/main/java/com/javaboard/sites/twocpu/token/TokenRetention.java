package com.javaboard.sites.twocpu.token;

import com.javaboard.config.StorageTimeZone;
import com.javaboard.service.system.JobLabel;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

/**
 * 입금자 이름을 오래 두지 않습니다: 처리한 입금과 돈을 받지 않은 신청은 90일, 돈을 받은 신청은 5년(전자상거래법의 대금결제 기록) 뒤에
 * 지웁니다. 끝난 장터 광고도 90일 뒤에
 * 지웁니다. 아직 처리하지 않은 입금은 관리자가 볼 때까지 둡니다.
 */
@Component
class TokenRetention {

    static final Duration DONE = Duration.ofDays(90);
    static final int PAID_YEARS = 5;

    private final TokenDepositRepository deposits;
    private final TokenOrderRepository orders;
    private final MarketTopRepository tops;

    TokenRetention(TokenDepositRepository deposits, TokenOrderRepository orders, MarketTopRepository tops) {
        this.tops = tops;
        this.deposits = deposits;
        this.orders = orders;
    }

    @JobLabel("장터 토큰 입금 기록 정리")
    @Scheduled(cron = "0 40 4 * * *", zone = "${" + StorageTimeZone.PROPERTY + ":Asia/Seoul}")
    @Transactional
    public void run() {
        var now = Instant.now();
        deposits.deleteOthersBefore(TokenDeposit.Status.WAITING, now.minus(DONE));
        tops.deleteEndedBefore(now.minus(DONE));
        orders.deleteUnpaidBefore(now.minus(DONE));
        orders.deletePaidBefore(now.atZone(ZoneOffset.UTC).minusYears(PAID_YEARS).toInstant());
    }
}
