package com.javaboard.sites.twocpu.token;

import com.javaboard.support.InParallel;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** 같은 순간의 두 요청에도 토큰이 맞고, 입금자 이름은 정한 기간만 남습니다. 아이디는 "tkk-"로 시작합니다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class TokenKeepingTest extends TokenTestBase {

    @Autowired
    private TokenRetention retention;
    @Autowired
    private TokenMemberCleaner cleaner;
    @Autowired
    private TokenHolders holders;

    @BeforeAll
    void seed() {
        market("tkk");
    }

    private TokenOrder order(long member, String depositor) {
        return orders.save(new TokenOrder(member, 50, 50_000, depositor, Instant.now().plus(Duration.ofDays(1))));
    }

    @Test
    void tokensAreNotSpentTwice() throws Exception {
        long member = seller("tkk-spender", "동시판매자");
        give(member, 3);
        var spent = InParallel.run(6, n -> transaction.execute(status -> ledger.change(member, -1, "글쓰기")));
        assertThat(spent).filteredOn(done -> done).hasSize(3);
        assertThat(ledger.balance(member)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT SUM(delta) FROM twocpu_token_histories WHERE user_id = ?", Long.class, member)).isZero();
    }

    @Test
    void anOrderIsPaidOnceWhoeverComesFirst() throws Exception {
        long member = seller("tkk-payer", "동시입금자");
        var order = order(member, "동시입금");
        InParallel.run(4, n -> {
            try {
                if (n == 0) {
                    arriving.confirm(order.getId());
                } else {
                    arriving.receive("trx_same_" + n, "동시입금", 50_000, Instant.now());
                }
            } catch (com.javaboard.exception.BusinessException alreadyPaid) {
                assertThat(alreadyPaid.getStatus().value()).isEqualTo(409);
            }
            return null;
        });
        assertThat(ledger.balance(member)).isEqualTo(50);
    }

    @Test
    void whoStillHasTokensIsNotPurgedForNotComing() {
        long holder = seller("tkk-holder", "토큰남은판매자");
        long spent = seller("tkk-spent", "토큰다쓴판매자");
        give(holder, 2);
        give(spent, 1);
        give(spent, -1);
        assertThat(holders.kept(List.of(holder, spent), Instant.now())).containsExactly(holder);
    }

    @Test
    void namesGoAfterTheirTimeAndPaidOrdersStayFiveYears() {
        long member = seller("tkk-old", "오래된판매자");
        var unpaid = order(member, "안낸이름").getId();
        var paid = order(member, "낸이름").getId();
        arriving.receive("trx_old", "낸이름", 50_000, Instant.now());
        arriving.receive("trx_open", "모르는이름", 1_000, Instant.now());
        var old = Timestamp.from(Instant.now().minus(Duration.ofDays(91)));
        jdbcTemplate.update("UPDATE twocpu_token_deposits SET created_at = ? WHERE external_id IN ('trx_old', 'trx_open')", old);
        jdbcTemplate.update("UPDATE twocpu_token_orders SET expires_at = ? WHERE id IN (?, ?)", old, unpaid, paid);
        retention.run();
        assertThat(deposits.existsByExternalId("trx_old")).isFalse();
        assertThat(deposits.existsByExternalId("trx_open")).as("nobody looked at it yet").isTrue();
        assertThat(orders.existsById(unpaid)).isFalse();
        assertThat(orders.existsById(paid)).isTrue();

        transaction.executeWithoutResult(status -> cleaner.clean(member));
        assertThat(ledger.has(member)).isFalse();
        assertThat(orders.findById(paid).orElseThrow().getUserId()).as("the payment stays without whose it was").isNull();
        jdbcTemplate.update("UPDATE twocpu_token_orders SET paid_at = ? WHERE id = ?",
                Timestamp.from(Instant.now().minus(Duration.ofDays(5 * 366))), paid);
        retention.run();
        assertThat(orders.existsById(paid)).isFalse();
    }
}
