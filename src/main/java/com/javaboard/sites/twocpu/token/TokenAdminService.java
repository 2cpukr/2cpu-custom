package com.javaboard.sites.twocpu.token;

import com.javaboard.domain.member.MemberStatus;
import com.javaboard.domain.member.User;
import com.javaboard.exception.BusinessException;
import com.javaboard.security.AdminAccounts;
import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.service.member.MemberLookup;
import com.javaboard.service.message.MessageService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 관리자가 "장터 토큰"에서 하는 일. 모두 업무와 같은 트랜잭션에서 감사 로그에 남깁니다({@link TokenAuditAction}). */
@Service
public class TokenAdminService {

    private final TokenDeposits deposits;
    private final TokenLedger ledger;
    private final MarketTops tops;
    private final MessageService messages;
    private final MemberLookup members;
    private final AdminAccounts admins;
    private final AuditRecorder auditRecorder;

    TokenAdminService(TokenDeposits deposits, TokenLedger ledger, MemberLookup members, AdminAccounts admins,
                      AuditRecorder auditRecorder, MarketTops tops, MessageService messages) {
        this.tops = tops;
        this.messages = messages;
        this.deposits = deposits;
        this.ledger = ledger;
        this.members = members;
        this.admins = admins;
        this.auditRecorder = auditRecorder;
    }

    public record Granted(String nickname, int tokens, long balance) {
    }

    public record Paid(int tokens) {
    }

    /** 토큰을 줄 수 없는 닉네임이면 거절합니다. */
    @Transactional(readOnly = true)
    public User requireReceiver(String nickname) {
        return members.byNickname(nickname.strip()).filter(user -> user.getStatus() != MemberStatus.WITHDRAWN)
                .filter(user -> admins.of(user.getId()).map(admin -> admin.memberSide()).orElse(true))
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "nickname", MemberLookup.NOBODY));
    }

    @Transactional
    public Granted grant(TokenGrantRequest request) {
        if (request.tokens() == 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "tokens", "1개 이상을 입력하세요.");
        }
        var member = requireReceiver(request.nickname());
        if (!ledger.change(member.getId(), request.tokens(), request.reason().strip())) {
            throw new BusinessException(HttpStatus.CONFLICT, "tokens",
                    "가진 것보다 많이 뺄 수 없습니다. 지금 %,d개입니다.".formatted(ledger.balance(member.getId())));
        }
        auditRecorder.recordAdminAction(TokenAuditAction.TWOCPU_TOKEN_GRANT, String.valueOf(member.getId()), "tokens=" + request.tokens());
        return new Granted(request.nickname().strip(), request.tokens(), ledger.balance(member.getId()));
    }

    @Transactional
    public Paid confirm(Long orderId) {
        var order = deposits.confirm(orderId);
        auditRecorder.recordAdminAction(TokenAuditAction.TWOCPU_TOKEN_CONFIRM, String.valueOf(orderId), "tokens=" + order.getTokens());
        return new Paid(order.getTokens());
    }

    @Transactional
    public Paid assign(Long depositId, TokenAssignRequest request) {
        deposits.assign(depositId, request.orderId(), request.tokens());
        auditRecorder.recordAdminAction(TokenAuditAction.TWOCPU_TOKEN_ASSIGN, String.valueOf(depositId),
                "order=" + request.orderId() + ", tokens=" + request.tokens());
        return new Paid(request.tokens());
    }

    /** 장터 맨 위 광고를 내립니다. 남은 기간과 겹친 만큼의 토큰을 돌려주고 쪽지로 알립니다. */
    @Transactional
    public Paid endTop(Long topId) {
        var ended = tops.end(topId, true).orElseThrow(() -> new BusinessException(HttpStatus.CONFLICT, "이미 끝난 광고입니다."));
        messages.sendFromSite(ended.userId(), "장터 광고를 내렸습니다", "관리자가 장터 맨 위의 광고를 내렸습니다."
                + (ended.refund() > 0 ? " 토큰 %,d개를 돌려드렸습니다.".formatted(ended.refund()) : ""), null);
        auditRecorder.recordAdminAction(TokenAuditAction.TWOCPU_TOKEN_TOP_END, String.valueOf(topId), "tokens=" + ended.refund());
        return new Paid(ended.refund());
    }

    /** 기한이 지나도록 돈이 오지 않은 신청을 뺍니다. */
    @Transactional
    public void drop(Long orderId) {
        deposits.drop(orderId);
        auditRecorder.recordAdminAction(TokenAuditAction.TWOCPU_TOKEN_DROP, String.valueOf(orderId), null);
    }

    @Transactional
    public void dismiss(Long depositId) {
        deposits.dismiss(depositId);
        auditRecorder.recordAdminAction(TokenAuditAction.TWOCPU_TOKEN_DISMISS, String.valueOf(depositId), null);
    }
}
