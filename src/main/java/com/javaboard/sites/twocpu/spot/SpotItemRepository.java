package com.javaboard.sites.twocpu.spot;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface SpotItemRepository extends JpaRepository<SpotItem, Long> {

    List<SpotItem> findByOrderIdInOrderByIdAsc(Collection<Long> orderIds);

    record Taken(Long spotId, LocalDate from, LocalDate to) {
    }

    /** {@code from}부터 자리를 차지한 광고: 확인하는 중, 기한 안에서 입금을 기다리는 중, 돈을 낸 것. {@code exceptOrder}의 것은 뺍니다. */
    @Query("select new com.javaboard.sites.twocpu.spot.SpotItemRepository$Taken(i.spotId, i.startsOn, i.endsOn) "
            + "from SpotItem i join SpotOrder o on o.id = i.orderId where i.spotId in :spotIds and i.endsOn >= :from "
            + "and i.status in (com.javaboard.sites.twocpu.spot.SpotItem$Status.REVIEW, com.javaboard.sites.twocpu.spot.SpotItem$Status.APPROVED) "
            + "and (o.status in (com.javaboard.sites.twocpu.spot.SpotOrder$Status.REVIEW, com.javaboard.sites.twocpu.spot.SpotOrder$Status.PAID) "
            + "or o.status = com.javaboard.sites.twocpu.spot.SpotOrder$Status.WAITING and o.expiresAt > :now) and o.id <> :exceptOrder")
    List<Taken> findTaken(Collection<Long> spotIds, LocalDate from, Instant now, Long exceptOrder);

    /** 관리자가 볼 것: 확인하는 신청의 광고와, 나오고 있는 광고의 바꿀 그림. */
    @Query("select i from SpotItem i join SpotOrder o on o.id = i.orderId where "
            + "i.status = com.javaboard.sites.twocpu.spot.SpotItem$Status.REVIEW and o.status = com.javaboard.sites.twocpu.spot.SpotOrder$Status.REVIEW "
            + "or i.nextImageFile is not null order by i.id")
    List<SpotItem> findToReview(Limit most);

    @Query("select count(i) from SpotItem i join SpotOrder o on o.id = i.orderId where "
            + "i.status = com.javaboard.sites.twocpu.spot.SpotItem$Status.REVIEW and o.status = com.javaboard.sites.twocpu.spot.SpotOrder$Status.REVIEW "
            + "or i.nextImageFile is not null")
    long countToReview();

    @Query("select i from SpotItem i join SpotOrder o on o.id = i.orderId where i.id = :id and o.userId = :userId")
    Optional<SpotItem> findOwn(Long id, Long userId);

    @Query("select i.bannerId from SpotItem i where i.bannerId is not null and i.endsOn >= :from")
    List<Long> findBannerIds(LocalDate from);

    /** 돈을 받아 올렸고 아직 끝나지 않은 광고. */
    @Query("select i from SpotItem i where i.bannerId is not null and i.status = com.javaboard.sites.twocpu.spot.SpotItem$Status.APPROVED "
            + "and i.endsOn >= :today order by i.id")
    List<SpotItem> findLive(LocalDate today);

    /** 그 광고들의 배너. */
    @Query("select i.bannerId from SpotItem i where i.bannerId is not null and i.status = com.javaboard.sites.twocpu.spot.SpotItem$Status.APPROVED "
            + "and i.endsOn >= :today")
    List<Long> findLiveBannerIds(LocalDate today);

    /** 내렸고 돌려줄 돈을 아직 보내지 않은 광고의 수. */
    @Query("select count(i) from SpotItem i where i.refund > 0 and i.refundSentAt is null")
    long countRefundsDue();

    @Query("select coalesce(sum(i.refund), 0) from SpotItem i where i.orderId = :orderId")
    long sumRefunds(Long orderId);

    /** 그 회원이 같은 자리를 {@code after} 뒤로 이미 더 산(신청한) 수. */
    @Query("select count(i) from SpotItem i join SpotOrder o on o.id = i.orderId where o.userId = :userId and i.spotId = :spotId and i.startsOn > :after "
            + "and i.status in (com.javaboard.sites.twocpu.spot.SpotItem$Status.REVIEW, com.javaboard.sites.twocpu.spot.SpotItem$Status.APPROVED) "
            + "and (o.status in (com.javaboard.sites.twocpu.spot.SpotOrder$Status.REVIEW, com.javaboard.sites.twocpu.spot.SpotOrder$Status.PAID) "
            + "or o.status = com.javaboard.sites.twocpu.spot.SpotOrder$Status.WAITING and o.expiresAt > :now)")
    long countNext(Long userId, Long spotId, LocalDate after, Instant now);

    /** 그림 파일: 끝난 지 오래되지 않은 광고의 것(다시 사거나 통계를 볼 때 보임)과 바꿀 그림. */
    @Query("select i.imageFile from SpotItem i where i.endsOn >= :from")
    List<String> findImages(LocalDate from);

    @Query("select i.nextImageFile from SpotItem i where i.nextImageFile is not null")
    List<String> findNextImages();

}
