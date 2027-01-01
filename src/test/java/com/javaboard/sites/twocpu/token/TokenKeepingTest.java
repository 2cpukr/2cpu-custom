package com.javaboard.sites.twocpu.token;

import com.javaboard.service.mail.MailSettings;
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
    @Autowired
    private TokenIdleNotices notices;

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
    void whoStillHasTokensIsKeptForTenYears() {
        long holder = seller("tkk-holder", "토큰남은판매자");
        long spent = seller("tkk-spent", "토큰다쓴판매자");
        give(holder, 2);
        give(spent, 1);
        give(spent, -1);
        assertThat(holders.kept(List.of(holder, spent), Instant.now())).containsExactly(holder);

        var visited = "UPDATE users SET created_at = ?, last_login_at = ? WHERE id = ?";
        var nineYears = Timestamp.from(Instant.now().minus(Duration.ofDays(9 * 366)));
        jdbcTemplate.update(visited, nineYears, nineYears, holder);
        assertThat(holders.kept(List.of(holder), Instant.now())).containsExactly(holder);
        var tenYears = Timestamp.from(Instant.now().minus(Duration.ofDays(10 * 366)));
        jdbcTemplate.update(visited, tenYears, null, holder);
        assertThat(holders.kept(List.of(holder), Instant.now())).isEmpty();
    }

    @Test
    void whoStillHasTokensIsToldOnceAfterFiveYears() {
        long holder = seller("tkk-away", "멀리간판매자");
        long lately = seller("tkk-lately", "얼마전판매자");
        give(holder, 1_200);
        give(lately, 1);
        jdbcTemplate.update("UPDATE user_profiles SET email = ? WHERE user_id = ?", "tkk-away@example.test", holder);
        jdbcTemplate.update("UPDATE user_profiles SET email = ? WHERE user_id = ?", "tkk-lately@example.test", lately);
        visitedDaysAgo(lately, 4 * 365);
        visitedDaysAgo(holder, 5 * 366);

        siteSettings().put(MailSettings.HOST_KEY, "localhost");
        siteSettings().put(MailSettings.FROM_KEY, "2cpu <no-reply@example.test>");
        siteSettings().put(MailSettings.SITE_URL_KEY, "https://board.example.test");
        assertThat(notices.run()).isEqualTo(1);
        assertThat(notices.run()).as("한 번만").isZero();
        // 받는 서버가 없으므로 보낼 함에 남아 있습니다.
        var mails = jdbcTemplate.queryForList("SELECT payload FROM outbox_jobs WHERE kind = 'MAIL'", String.class);
        assertThat(mails).singleElement().asString().contains("tkk-away@example.test", "남은 장터 토큰 안내",
                "토큰 1,200개가 그대로", "https://board.example.test/login", "까지 한 번도").doesNotContain("{토큰}", "{정리날짜}", "{사이트이름}");

        // 왔다가 다시 오래 안 오면 또 알리고, 10년이 다 되면 정리 안내가 대신 갑니다.
        jdbcTemplate.update("UPDATE twocpu_token_accounts SET idle_told_at = ? WHERE user_id = ?",
                Timestamp.from(Instant.now().minus(Duration.ofDays(6 * 366))), holder);
        assertThat(notices.run()).isEqualTo(1);
        jdbcTemplate.update("UPDATE twocpu_token_accounts SET idle_told_at = NULL WHERE user_id = ?", holder);
        visitedDaysAgo(holder, 10 * 366);
        assertThat(notices.run()).isZero();
        jdbcTemplate.update("DELETE FROM outbox_jobs WHERE kind = 'MAIL'");
    }

    private void visitedDaysAgo(long member, int days) {
        var at = Timestamp.from(Instant.now().minus(Duration.ofDays(days)));
        jdbcTemplate.update("UPDATE users SET created_at = ?, last_login_at = ? WHERE id = ?", at, at, member);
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
