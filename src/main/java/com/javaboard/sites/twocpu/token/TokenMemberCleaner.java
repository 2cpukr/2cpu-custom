package com.javaboard.sites.twocpu.token;

import com.javaboard.service.member.MemberDataCleaner;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 회원이 완전히 지워질 때: 토큰과 내역, 장터 광고, 돈을 받지 않은 신청은 지우고, 돈을 받은 신청은 회원과의 연결만 끊어 정한 기간까지 둡니다
 * ({@link TokenRetention}).
 */
@Component
class TokenMemberCleaner implements MemberDataCleaner {

    private final EntityManager entityManager;

    TokenMemberCleaner(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public List<Class<?>> entities() {
        return List.of(TokenAccount.class, TokenHistory.class, TokenOrder.class, MarketTop.class);
    }

    @Override
    public void clean(Long userId) {
        MemberDataCleaner.execute(entityManager, userId,
                "delete from TokenAccount a where a.userId = :id",
                "delete from MarketTop t where t.userId = :id",
                "delete from TokenHistory h where h.userId = :id",
                "delete from TokenOrder o where o.userId = :id and o.paidAt is null",
                "update TokenOrder o set o.userId = null where o.userId = :id");
    }
}
