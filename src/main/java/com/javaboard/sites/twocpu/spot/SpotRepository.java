package com.javaboard.sites.twocpu.spot;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface SpotRepository extends JpaRepository<Spot, Long> {

    List<Spot> findAllByOrderByIdAsc();

    Optional<Spot> findFirstByGroupIdOrderById(Long groupId);

    /** 자리를 세고 차지하는 동안 잡습니다. 늘 번호 순서로 잡아 서로 기다리다 멈추지 않습니다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Spot s where s.id in :ids order by s.id")
    List<Spot> lock(Collection<Long> ids);
}
