package com.javaboard.sites.twocpu.legacy;

import com.javaboard.service.member.MemberDataCleaner;
import com.javaboard.service.member.idle.IdleMemberKeeper;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 오래 안 온 회원 정리는 옮겨 온 회원을 옮긴 날부터 셉니다(사용자 결정 2027-01-01): 옛 사이트의 마지막 방문이 몇 년 전이어도
 * 새 사이트를 알 시간을 줍니다.
 */
@Component
class MovedMembers implements IdleMemberKeeper, MemberDataCleaner {

    private final EntityManager entityManager;

    MovedMembers(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public Set<Long> kept(Collection<Long> memberIds, Instant lastVisitBefore) {
        return new HashSet<>(entityManager.createQuery("select m.userId from MovedMember m where m.userId in :ids and m.movedAt >= :before",
                Long.class).setParameter("ids", memberIds).setParameter("before", lastVisitBefore).getResultList());
    }

    @Override
    public List<Class<?>> entities() {
        return List.of(MovedMember.class);
    }

    @Override
    public void clean(Long userId) {
        MemberDataCleaner.execute(entityManager, userId, "delete from MovedMember m where m.userId = :id");
    }
}
