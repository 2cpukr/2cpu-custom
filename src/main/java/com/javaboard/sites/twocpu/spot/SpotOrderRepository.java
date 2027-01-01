package com.javaboard.sites.twocpu.spot;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

interface SpotOrderRepository extends JpaRepository<SpotOrder, Long> {

    Page<SpotOrder> findAllByOrderByIdDesc(Pageable page);

    Page<SpotOrder> findByUserIdAndStatusNotOrderByIdDesc(Long userId, SpotOrder.Status status, Pageable page);

    boolean existsByUserIdAndStatusNot(Long userId, SpotOrder.Status status);

    List<SpotOrder> findByUserIdAndStatusIn(Long userId, List<SpotOrder.Status> statuses);

    List<SpotOrder> findByStatusAndUserIdNotNullAndExpiresAtAfter(SpotOrder.Status status, Instant now);

    /** 기한 안에서 입금을 기다리는 수. */
    long countByStatusAndUserIdNotNullAndExpiresAtAfter(SpotOrder.Status status, Instant now);

    /** 돈을 받지 않은 오래된 신청에 든 광고, 그다음 그 신청. */
    @Modifying
    @Query("delete from SpotItem i where i.orderId in (select o.id from SpotOrder o where o.paidAt is null and o.createdAt < :before "
            + "and (o.expiresAt is null or o.expiresAt < :before))")
    int deleteUnpaidItemsBefore(Instant before);

    @Modifying
    @Query("delete from SpotOrder o where o.paidAt is null and o.createdAt < :before and (o.expiresAt is null or o.expiresAt < :before)")
    int deleteUnpaidBefore(Instant before);

    @Modifying
    @Query("delete from SpotItem i where i.orderId in (select o.id from SpotOrder o where o.paidAt < :before)")
    int deletePaidItemsBefore(Instant before);

    @Modifying
    @Query("delete from SpotOrder o where o.paidAt < :before")
    int deletePaidBefore(Instant before);

    /** 세금계산서를 보낸 뒤에는 이메일이 필요 없습니다. */
    @Modifying
    @Query("update SpotOrder o set o.taxEmail = null where o.taxEmail is not null and o.taxIssuedAt < :before")
    int forgetTaxEmailsBefore(Instant before);
}
