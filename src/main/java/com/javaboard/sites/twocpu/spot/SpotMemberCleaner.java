package com.javaboard.sites.twocpu.spot;

import com.javaboard.service.member.MemberDataCleaner;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Component;

import java.util.List;

/** 회원이 완전히 지워질 때: 돈을 받지 않은 광고 신청은 지우고, 받은 것은 회원과의 연결만 끊어 정한 기간까지 둡니다({@link SpotRetention}). */
@Component
class SpotMemberCleaner implements MemberDataCleaner {

    private final EntityManager entityManager;

    SpotMemberCleaner(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public List<Class<?>> entities() {
        return List.of(SpotOrder.class);
    }

    @Override
    public void clean(Long userId) {
        MemberDataCleaner.execute(entityManager, userId,
                "delete from SpotItem i where i.orderId in (select o.id from SpotOrder o where o.userId = :id and o.paidAt is null)",
                "delete from SpotOrder o where o.userId = :id and o.paidAt is null",
                "update SpotOrder o set o.userId = null where o.userId = :id");
    }
}
