package com.javaboard.sites.twocpu.legacy;

import com.javaboard.security.SitePublicPages;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * 옛 2cpu.co.kr 글 주소({@code /bbs/board.php?bo_table=..&wr_id=..})로 들어온 사람·검색엔진을 옮긴 글로 영구 이동(301)
 * 시킵니다. 옮기지 않은 글은 그 게시판 목록, 옮기지 않은 게시판은 404. 로그인하지 않은 방문자도 열 수 있게 javaboard {@link SitePublicPages}로 엽니다.
 */
@Controller
public class LegacyUrlController {

    static final String BOARD_PAGE = "/bbs/board.php";

    @Configuration
    static class Visitors {
        @Bean
        SitePublicPages twoCpuLegacyAddresses() {
            return () -> List.of(BOARD_PAGE);
        }
    }

    private final LegacyUrls urls;

    public LegacyUrlController(LegacyUrls urls) {
        this.urls = urls;
    }

    @GetMapping(BOARD_PAGE)
    public ResponseEntity<Void> board(@RequestParam(name = "bo_table", required = false) String boTable,
                                      @RequestParam(name = "wr_id", required = false) String wrId) {
        Long id = wrId != null && wrId.matches("\\d{1,18}") ? Long.valueOf(wrId) : null;
        var target = urls.boardPage(boTable, id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return ResponseEntity.status(HttpStatus.MOVED_PERMANENTLY).header(HttpHeaders.LOCATION, target).build();
    }
}
