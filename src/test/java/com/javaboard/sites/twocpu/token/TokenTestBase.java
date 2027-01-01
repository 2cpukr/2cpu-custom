package com.javaboard.sites.twocpu.token;

import com.javaboard.domain.security.AclPermission;
import com.javaboard.domain.security.AclPolicy;
import com.javaboard.domain.security.AclSubjectType;
import com.javaboard.domain.board.Board;
import com.javaboard.domain.board.BoardGroup;
import com.javaboard.domain.board.BoardSettings;
import com.javaboard.domain.board.DeletedCommentDisplay;
import com.javaboard.domain.member.UserGroup;
import com.javaboard.domain.member.UserGroupMember;
import com.javaboard.domain.point.BoardPointSettings;
import com.javaboard.repository.board.BoardGroupRepository;
import com.javaboard.repository.board.BoardRepository;
import com.javaboard.repository.member.UserGroupMemberRepository;
import com.javaboard.repository.member.UserGroupRepository;
import com.javaboard.repository.member.UserRepository;
import com.javaboard.repository.point.BoardPointSettingsRepository;
import com.javaboard.support.WebIntegrationTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** 장터 토큰 테스트의 바탕: 글값이 1,000점인 장터 하나와 그 판매자 그룹, 페이싱크가 보내는 알림. 이름은 클래스마다 다른 {@code key}로 시작합니다. */
public abstract class TokenTestBase extends WebIntegrationTest {

    protected static final String PASSWORD = "Token!pass1";

    @Autowired
    TokenLedger ledger;
    @Autowired
    TokenOrderRepository orders;
    @Autowired
    TokenDepositRepository deposits;
    @Autowired
    TokenDeposits arriving;
    @Autowired
    protected TransactionTemplate transaction;
    @Autowired
    private UserRepository users;
    @Autowired
    private BoardGroupRepository groups;
    @Autowired
    private BoardRepository boards;
    @Autowired
    private UserGroupRepository userGroups;
    @Autowired
    private UserGroupMemberRepository memberships;
    @Autowired
    private BoardPointSettingsRepository boardPoints;
    @Value("${twocpu.paysync.webhook-secret}")
    private String secret;

    private UserGroup sellers;

    protected Board market(String key) {
        var group = groups.save(new BoardGroup(key + "_group", key + " 그룹", 0, true));
        for (var permission : new AclPermission[]{AclPermission.LIST, AclPermission.READ}) {
            allow(group.getId(), permission, "1");
        }
        allow(group.getId(), AclPermission.WRITE, "2");
        sellers = userGroups.save(new UserGroup(key.toUpperCase() + "_SELLERS", key + " 판매자", null));
        var board = boards.save(new Board(group, key + "_market", new BoardSettings("중고장터", null, 5, DeletedCommentDisplay.SHOW_TEXT, 0, true)));
        jdbcTemplate.update("UPDATE boards SET skin = 'market', skin_options = ? WHERE id = ?",
                "relistPercent=100\nrelistGroup=" + sellers.getId(), board.getId());
        var rules = new BoardPointSettings(board.getId());
        rules.change(true, -1000, 0, 0, 0, 0, 0);
        boardPoints.save(rules);
        siteSettings().set("point.enabled", true);
        siteSettings().set("point.login", 0);
        siteSettings().set(TokenSettings.PER_POST.key(), 1);
        siteSettings().set(TokenSettings.WON.key(), 1000);
        siteSettings().put(TokenSettings.PACKAGES_KEY, "50,100,200");
        siteSettings().put(TokenSettings.ACCOUNT_KEY, "국민은행 000000-00-000000 투씨피유");
        return board;
    }

    private void allow(Long group, AclPermission permission, String level) {
        aclPolicyRepository.save(AclPolicy.allow("BOARD_GROUP", String.valueOf(group), permission, AclSubjectType.LEVEL, level));
    }

    protected long seller(String username, String nickname) {
        var user = members().member(username, PASSWORD, nickname);
        memberships.save(new UserGroupMember(user, sellers));
        jdbcTemplate.update("UPDATE users SET points = 5000 WHERE id = ?", user.getId());
        return user.getId();
    }

    /** 판매자 그룹에서 뺍니다. */
    protected void noLongerSeller(long member) {
        jdbcTemplate.update("DELETE FROM user_group_members WHERE user_id = ? AND group_id = ?", member, sellers.getId());
    }

    protected HttpClient signedIn(String username) throws Exception {
        var client = browser();
        loginMember(client, username, PASSWORD);
        return client;
    }

    protected String page(HttpClient client, String path) throws Exception {
        var response = get(client, path);
        assertThat(response.statusCode()).as(path).isEqualTo(200);
        return response.body();
    }

    protected void give(long member, int tokens) {
        transaction.executeWithoutResult(status -> assertThat(ledger.change(member, tokens, "시험")).isTrue());
    }

    long points(long member) {
        return jdbcTemplate.queryForObject("SELECT points FROM users WHERE id = ?", Long.class, member);
    }

    /** 신청을 화면에서 하고 그 신청을 돌려줍니다. */
    TokenOrder buy(HttpClient client, long member, int tokens, String depositor) throws Exception {
        assertThat(location(submitForm(client, TokenController.BUY, TokenController.BUY,
                Map.of("tokens", tokens, "depositor", depositor)))).isEqualTo(TokenController.BUY);
        return orders.findFirstByUserIdAndStatusAndExpiresAtAfterOrderByIdDesc(member, TokenOrder.Status.WAITING, Instant.now()).orElseThrow();
    }

    protected static String deposited(String id, String name, long amount) {
        return """
                {"id":"evt_%s","type":"transaction.created","timestamp":"2026-12-31T04:00:00Z","data":{"id":"%s","bankAccount":{"id":"acc_1"},\
                "depositorName":"%s","amount":%d,"status":"UNMATCHED","matchedInvoiceId":null,"receivedAt":"2026-12-31T13:00:00+09:00"}}"""
                .formatted(id, id, name, amount);
    }

    /** 페이싱크가 보내는 그대로: 서명과 보낸 때를 붙여서. */
    protected HttpResponse<String> hook(String body) throws Exception {
        return hook(body, Instant.now(), body);
    }

    HttpResponse<String> hook(String body, Instant sent, String signedBody) throws Exception {
        var time = String.valueOf(sent.getEpochSecond());
        return send(request(PaySyncController.PATH).header("Content-Type", "application/json").header("webhook-id", "msg_1")
                .header("webhook-timestamp", time).header("webhook-signature", PaySyncTest.signature(secret, "msg_1", time, signedBody))
                .POST(HttpRequest.BodyPublishers.ofString(body)));
    }
}
