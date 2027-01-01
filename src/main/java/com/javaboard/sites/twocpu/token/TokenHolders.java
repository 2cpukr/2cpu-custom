package com.javaboard.sites.twocpu.token;

import com.javaboard.service.member.idle.IdleMemberCleanup;
import com.javaboard.service.member.idle.IdleMemberKeeper;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.Set;

/**
 * 토큰이 남은 회원은 돈을 내고 산 것이 있으므로 {@value #YEARS}년 동안 오지 않아야 정리합니다(사용자 결정 2027-01-01 "상거래
 * 회원이니 10년"). 안내 메일은 그 30일 전에 나가고, 그보다 먼저 한 번
 * 알립니다({@link TokenIdleNotices}).
 */
@Component
class TokenHolders implements IdleMemberKeeper {

    static final int YEARS = 10;

    private final TokenAccountRepository accounts;

    TokenHolders(TokenAccountRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    public Set<Long> kept(Collection<Long> memberIds, Instant lastVisitBefore) {
        return accounts.findHolders(memberIds, keptSince(Instant.now()));
    }

    /** 이때 뒤에 온 회원은 남깁니다. 정리는 안내하고 30일 뒤이므로, 안내할 수 있게 그만큼 먼저 놓아줍니다. */
    static Instant keptSince(Instant now) {
        return now.atOffset(ZoneOffset.UTC).minusYears(YEARS).toInstant().plus(IdleMemberCleanup.NOTICE);
    }
}
