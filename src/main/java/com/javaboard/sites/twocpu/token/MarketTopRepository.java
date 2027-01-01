package com.javaboard.sites.twocpu.token;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

interface MarketTopRepository extends JpaRepository<MarketTop, Long> {

    /** 아직 끝내지 않은 것, 먼저 산 것부터. */
    List<MarketTop> findByEndedAtIsNullOrderById();

    /** 이 글의 아직 끝내지 않은 것: 지금 보이는 것과, 기간이 다 됐지만 아직 끝내지 않은 것. */
    List<MarketTop> findByArticleIdAndEndedAtIsNullOrderById(Long articleId);

    /** 잡기 전에 회원과 번호만 읽음: 엔티티로 읽어 두면 기다린 뒤에도 옛 상태가 보입니다. */
    @Query("select t.userId from MarketTop t where t.id = :id")
    Optional<Long> findUserId(Long id);

    @Query("select t.id from MarketTop t where t.articleId = :articleId and t.endedAt is null order by t.id")
    List<Long> findOpenIds(Long articleId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from MarketTop t where t.id = :id")
    Optional<MarketTop> findLocked(Long id);

    /** 이 장터에서 단독으로 쓰고 있는 자리들. */
    List<MarketTop> findByBoardIdAndPlaceIsNotNull(Long boardId);

    /** 같은 자리들을 잡고 읽음: 예약끼리, 예약과 늘리기가 차례로 되게. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from MarketTop t where t.boardId = :boardId and t.place is not null order by t.id")
    List<MarketTop> findPlacesLocked(Long boardId);

    /** 기다리는 예약, 먼저 한 것부터. */
    List<MarketTop> findByBoardIdAndWaitingTrueAndEndedAtIsNullOrderById(Long boardId);

    boolean existsByUserIdAndWaitingTrueAndEndedAtIsNull(Long userId);

    @Query("select distinct t.boardId from MarketTop t where t.waiting = true and t.endedAt is null")
    List<Long> findBoardsWithReservations();

    /** 기간이 다 된 것을 끝내고 쓰던 자리를 비웁니다. */
    @Modifying
    @Query("update MarketTop t set t.endedAt = t.endsAt, t.place = null where t.endedAt is null and t.waiting = false and t.endsAt <= :now")
    int endDue(Instant now);

    @Modifying
    @Query("delete from MarketTop t where t.endedAt < :before")
    int deleteEndedBefore(Instant before);
}
