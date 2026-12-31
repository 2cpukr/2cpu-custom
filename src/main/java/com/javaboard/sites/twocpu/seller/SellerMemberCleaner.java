package com.javaboard.sites.twocpu.seller;

import com.javaboard.service.member.MemberDataCleaner;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Component;

import java.util.List;

/** 회원이 완전히 지워질 때 판매자 신청도 지웁니다. */
@Component
class SellerMemberCleaner implements MemberDataCleaner {

    private final EntityManager entityManager;

    SellerMemberCleaner(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public List<Class<?>> entities() {
        return List.of(SellerRequest.class);
    }

    @Override
    public void clean(Long userId) {
        MemberDataCleaner.execute(entityManager, userId, "delete from SellerRequest r where r.userId = :id");
    }
}
