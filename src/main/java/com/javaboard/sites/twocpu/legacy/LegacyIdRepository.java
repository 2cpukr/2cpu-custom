package com.javaboard.sites.twocpu.legacy;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface LegacyIdRepository extends JpaRepository<LegacyId, LegacyId.Key> {

    /** 새 번호만 읽습니다(옛 주소 넘기기, 요청마다 한 번). */
    @Query("select l.newId from LegacyId l where l.kind = :kind and l.legacyKey = :key")
    Optional<Long> findNewId(@Param("kind") LegacyKind kind, @Param("key") String key);
}
