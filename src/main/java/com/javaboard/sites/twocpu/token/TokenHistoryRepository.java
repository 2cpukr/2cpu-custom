package com.javaboard.sites.twocpu.token;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

interface TokenHistoryRepository extends JpaRepository<TokenHistory, Long> {

    Page<TokenHistory> findByUserIdOrderByIdDesc(Long userId, Pageable page);
}
