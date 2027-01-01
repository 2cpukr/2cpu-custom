package com.javaboard.sites.twocpu.token;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.Set;

interface TokenAccountRepository extends JpaRepository<TokenAccount, Long> {

    /** 이 회원들 가운데 토큰이 남은 회원. */
    @Query("select a.userId from TokenAccount a where a.userId in :userIds and a.balance > 0")
    Set<Long> findHolders(Collection<Long> userIds);
}
