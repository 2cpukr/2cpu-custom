package com.javaboard.sites.twocpu.token;

import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface TokenOrderRepository extends JpaRepository<TokenOrder, Long> {

    Page<TokenOrder> findAllByOrderByIdDesc(Pageable page);

    /** 이 회원들이 산(돈을 낸) 토큰, 새로 산 것부터. */
    List<TokenOrder> findByUserIdInAndPaidAtNotNullOrderByPaidAtDescIdDesc(Collection<Long> userIds);

    record Lowest(Long orderId, Long balance) {
    }

    /** 이 신청들의 돈이 들어온 때부터(그때 넣은 토큰까지 더해) 지금까지 그 회원의 가장 적었던 잔액. */
    @Query("select new com.javaboard.sites.twocpu.token.TokenOrderRepository$Lowest(o.id, min(h.balanceAfter)) "
            + "from TokenOrder o join TokenHistory h on h.userId = o.userId and h.createdAt >= o.paidAt "
            + "where o.id in :orderIds group by o.id")
    List<Lowest> findLowestBalancesSince(Collection<Long> orderIds);

    Optional<TokenOrder> findFirstByUserIdAndStatusAndExpiresAtAfterOrderByIdDesc(Long userId, TokenOrder.Status status, Instant now);

    /** 이 금액을 기다리는 신청들. */
    List<TokenOrder> findByStatusAndAmountAndExpiresAtAfter(TokenOrder.Status status, int amount, Instant now);

    long countByStatusAndUserIdNotNullAndExpiresAtAfter(TokenOrder.Status status, Instant after);

    List<TokenOrder> findByUserIdAndStatus(Long userId, TokenOrder.Status status);

    /** 관리자가 입금을 이을 수 있는 신청: 기다리는 것과, 기한이 지났어도 {@code after} 뒤의 것. */
    List<TokenOrder> findByStatusAndUserIdNotNullAndExpiresAtAfterOrderByIdDesc(TokenOrder.Status status, Instant after, Limit most);

    /** 돈을 받지 않고 끝난 신청(취소했거나 기한이 지남) 가운데 오래된 것. */
    @Modifying
    @Query("delete from TokenOrder o where o.paidAt is null and o.expiresAt < :before")
    int deleteUnpaidBefore(Instant before);

    @Modifying
    @Query("delete from TokenOrder o where o.paidAt < :before")
    int deletePaidBefore(Instant before);
}
