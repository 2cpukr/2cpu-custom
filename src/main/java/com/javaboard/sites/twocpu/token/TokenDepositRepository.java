package com.javaboard.sites.twocpu.token;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

interface TokenDepositRepository extends JpaRepository<TokenDeposit, Long> {

    boolean existsByExternalId(String externalId);

    List<TokenDeposit> findByStatusOrderByReceivedAtDescIdDesc(TokenDeposit.Status status, Limit most);

    long countByStatus(TokenDeposit.Status status);

    @Modifying
    @Query("delete from TokenDeposit d where d.status <> :waiting and d.createdAt < :before")
    int deleteOthersBefore(TokenDeposit.Status waiting, Instant before);
}
