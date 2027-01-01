package com.javaboard.sites.twocpu.token;

import com.javaboard.service.member.idle.IdleMemberKeeper;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Collection;
import java.util.Set;

/** 토큰이 남은 회원은 오래 오지 않아도 정리하지 않습니다: 돈을 내고 산 것이라 쓰거나 돌려받을 때까지 둡니다. */
@Component
class TokenHolders implements IdleMemberKeeper {

    private final TokenAccountRepository accounts;

    TokenHolders(TokenAccountRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    public Set<Long> kept(Collection<Long> memberIds, Instant lastVisitBefore) {
        return accounts.findHolders(memberIds);
    }
}
