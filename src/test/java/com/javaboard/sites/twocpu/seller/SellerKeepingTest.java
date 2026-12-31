package com.javaboard.sites.twocpu.seller;

import com.javaboard.sites.twocpu.token.TokenTestBase;
import com.javaboard.support.InParallel;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** 판매자 신청은 회원마다 하나이고, 거절한 것은 30일만 남습니다. 아이디는 "slk-"로 시작합니다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SellerKeepingTest extends TokenTestBase {

    @Autowired
    private SellerRequests applying;
    @Autowired
    private SellerRequestRepository requests;
    @Autowired
    private SellerRetention retention;
    @Autowired
    private SellerMemberCleaner cleaner;

    @BeforeAll
    void seed() {
        market("slk");
    }

    private long member(String username, String nickname) {
        return members().member(username, PASSWORD, nickname).getId();
    }

    @Test
    void pressingTwiceIsOneApplication() throws Exception {
        long member = member("slk-twice", "두번누른회원");
        InParallel.run(4, n -> {
            applying.apply(member, "서버 " + n);
            return null;
        });
        assertThat(applying.of(member).step()).isEqualTo(SellerRequests.Step.WAITING);
    }

    @Test
    void aRefusalGoesAfterThirtyDaysAndARemovalStays() {
        long refused = old(member("slk-refused", "거절된지오랜회원"), SellerRequest.Status.REFUSED, 31);
        long recent = old(member("slk-recent", "막거절된회원"), SellerRequest.Status.REFUSED, 29);
        long removed = old(member("slk-removed", "뺀지오랜회원"), SellerRequest.Status.REMOVED, 400);
        retention.run();
        assertThat(requests.existsById(refused)).isFalse();
        assertThat(requests.existsById(recent)).isTrue();
        assertThat(requests.existsById(removed)).isTrue();
        transaction.executeWithoutResult(status -> cleaner.clean(removed));
        assertThat(requests.existsById(removed)).isFalse();
    }

    private long old(long member, SellerRequest.Status status, int days) {
        jdbcTemplate.update("INSERT INTO twocpu_seller_requests (user_id, status, changed_at) VALUES (?, ?, ?)", member, status.name(),
                Timestamp.from(Instant.now().minus(Duration.ofDays(days))));
        return member;
    }
}
