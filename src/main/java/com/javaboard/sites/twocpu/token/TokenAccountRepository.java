package com.javaboard.sites.twocpu.token;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;

interface TokenAccountRepository extends JpaRepository<TokenAccount, Long> {

    /** 이 회원들 가운데 토큰이 남았고 {@code since} 뒤에 온 적이 있는 회원(로그인한 적이 없으면 가입한 때로 봄). */
    @Query("select a.userId from TokenAccount a join User u on u.id = a.userId "
            + "where a.userId in :userIds and a.balance > 0 and coalesce(u.lastLoginAt, u.createdAt) >= :since")
    Set<Long> findHolders(Collection<Long> userIds, Instant since);

    record Untold(Long userId, long balance, String email, Instant lastVisit) {
    }

    /** {@code before} 전에 마지막으로 왔고 아직 알리지 않은, 토큰과 이메일이 있는 회원({@code since} 전에 온 회원은 정리 안내를 받음). */
    @Query("select new com.javaboard.sites.twocpu.token.TokenAccountRepository$Untold(a.userId, a.balance, p.email, "
            + "coalesce(u.lastLoginAt, u.createdAt)) from TokenAccount a join User u on u.id = a.userId "
            + "join UserProfile p on p.userId = a.userId where a.balance > 0 and p.email is not null "
            + "and u.status = com.javaboard.domain.member.MemberStatus.ACTIVE "
            + "and coalesce(u.lastLoginAt, u.createdAt) < :before and coalesce(u.lastLoginAt, u.createdAt) >= :since "
            + "and (a.idleToldAt is null or a.idleToldAt < coalesce(u.lastLoginAt, u.createdAt)) order by a.userId")
    List<Untold> findUntold(Instant before, Instant since, Limit most);

    /** 알린 때를 적습니다. {@code before} 뒤에 이미 적혀 있으면(같은 순간의 다른 서버) 0. */
    @Modifying
    @Query("update TokenAccount a set a.idleToldAt = :now where a.userId = :userId and (a.idleToldAt is null or a.idleToldAt < :before)")
    int markTold(Long userId, Instant now, Instant before);
}
