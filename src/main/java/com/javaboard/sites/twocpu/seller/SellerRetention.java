package com.javaboard.sites.twocpu.seller;

import com.javaboard.config.StorageTimeZone;
import com.javaboard.service.system.JobLabel;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** 거절한 신청은 다시 신청할 수 있게 되면 지웁니다. */
@Component
class SellerRetention {

    private final SellerRequestRepository requests;

    SellerRetention(SellerRequestRepository requests) {
        this.requests = requests;
    }

    @JobLabel("장터 판매자 신청 기록 정리")
    @Scheduled(cron = "0 45 4 * * *", zone = "${" + StorageTimeZone.PROPERTY + ":Asia/Seoul}")
    @Transactional
    public void run() {
        requests.deleteRefusedBefore(Instant.now().minus(SellerRequests.AGAIN));
    }
}
