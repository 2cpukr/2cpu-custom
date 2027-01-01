package com.javaboard.sites.twocpu.seller;

import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

interface SellerRequestRepository extends JpaRepository<SellerRequest, Long> {

    /** 기다리는 신청. 그 사이 탈퇴했거나 막힌 회원의 것은 뺍니다. */
    String WAITING = " from SellerRequest r join User u on u.id = r.userId "
            + "where r.status in (com.javaboard.sites.twocpu.seller.SellerRequest.Status.WAITING, "
            + "com.javaboard.sites.twocpu.seller.SellerRequest.Status.RETURNING) "
            + "and u.status = com.javaboard.domain.member.MemberStatus.ACTIVE";

    /** 기다리는 신청 하나와 그 회원이 가입한 때. */
    record Waiting(Long userId, String goods, SellerRequest.Status status, Instant appliedAt, Instant joinedAt) {
    }

    @Query("select new com.javaboard.sites.twocpu.seller.SellerRequestRepository$Waiting(r.userId, r.goods, r.status, r.changedAt, u.createdAt)"
            + WAITING + " order by r.changedAt desc, r.userId desc")
    List<Waiting> findWaiting(Limit most);

    @Query("select count(r)" + WAITING)
    long countWaiting();

    /** 이 그룹들에 든 회원과 처음 든 때, 나중에 된 회원부터. */
    record Seller(Long userId, Instant since) {
    }

    @Query(value = "select new com.javaboard.sites.twocpu.seller.SellerRequestRepository$Seller(m.user.id, min(m.assignedAt)) "
            + "from UserGroupMember m where m.group.id in :groups "
            + "and m.user.status <> com.javaboard.domain.member.MemberStatus.WITHDRAWN "
            + "group by m.user.id order by min(m.assignedAt) desc, m.user.id desc",
            countQuery = "select count(distinct m.user.id) from UserGroupMember m where m.group.id in :groups "
                    + "and m.user.status <> com.javaboard.domain.member.MemberStatus.WITHDRAWN")
    Page<Seller> findSellers(Collection<Long> groups, Pageable page);

    /** {@code [회원, 장터에 쓴 글 수]}. */
    @Query("select a.author.id, count(a) from ArticleSummary a where a.author.id in :members and a.board.skin = :skin "
            + "and a.notice = false group by a.author.id")
    List<Object[]> countPosts(Collection<Long> members, String skin);

    /** {@code [회원, 처리 완료한 신고를 받은 글·댓글·쪽지 수]}. */
    @Query("select r.targetAuthorId, count(distinct concat(cast(r.targetType as string), '-', cast(r.targetId as string))) "
            + "from BoardReport r where r.targetAuthorId in :members "
            + "and r.status = com.javaboard.domain.report.ReportStatus.DONE group by r.targetAuthorId")
    List<Object[]> countReports(Collection<Long> members);

    @Modifying
    @Query("delete from SellerRequest r where r.status = com.javaboard.sites.twocpu.seller.SellerRequest.Status.REFUSED "
            + "and r.changedAt < :before")
    int deleteRefusedBefore(Instant before);
}
