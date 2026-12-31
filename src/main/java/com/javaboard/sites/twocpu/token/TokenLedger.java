package com.javaboard.sites.twocpu.token;

import com.javaboard.service.member.MemberLookup;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 토큰 장부: 잔액과 내역을 함께 쓰는 유일한 곳. 포인트와 같이 회원 행을 잡고 바꾸므로 같은 순간의 두 요청도 차례로 셉니다.
 * 잔액은 0 아래로 내려가지 않습니다.
 */
@Component
class TokenLedger {

    private final TokenAccountRepository accounts;
    private final TokenHistoryRepository histories;
    private final MemberLookup members;
    private final EntityManager entityManager;

    TokenLedger(TokenAccountRepository accounts, TokenHistoryRepository histories, MemberLookup members,
                EntityManager entityManager) {
        this.accounts = accounts;
        this.histories = histories;
        this.members = members;
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public long balance(Long memberId) {
        return accounts.findById(memberId).map(TokenAccount::getBalance).orElse(0L);
    }

    /** 토큰을 산 적이나 받은 적이 있는지(다 썼어도 내역은 봅니다). */
    @Transactional(readOnly = true)
    public boolean has(Long memberId) {
        return accounts.existsById(memberId);
    }

    /** 더하거나(양수) 뺍니다(음수). 가진 것보다 많이 빼면 아무것도 바꾸지 않고 {@code false}. */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean change(Long memberId, long delta, String description) {
        members.hold(memberId);
        var account = accounts.findById(memberId).orElse(null);
        if (account != null) {
            entityManager.refresh(account); // 행을 잡기 전에 읽어 둔 값일 수 있음
        }
        if ((account == null ? 0 : account.getBalance()) + delta < 0) {
            return false;
        }
        if (account == null) {
            account = accounts.save(new TokenAccount(memberId));
        }
        account.add(delta);
        var said = description.length() > TokenHistory.DESCRIPTION ? description.substring(0, TokenHistory.DESCRIPTION) : description;
        histories.save(new TokenHistory(memberId, delta, account.getBalance(), said));
        return true;
    }
}
