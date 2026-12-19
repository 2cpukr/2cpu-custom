package com.javaboard.sites.twocpu.admin;

import java.util.List;

/**
 * CUSTOM 관리 화면(/admin/twocpu-home)에 모아 보이는 2cpu용 관리 항목. 값은 javaboard의 그 화면에서 고치고, 여기서는
 * 지금 값만 보이고 그 화면으로 바로 갑니다(javaboard 화면을 복제하지 않음). 새 2cpu 관리 항목은 이 목록에 한 줄 더합니다.
 */
final class TwoCpuAdminSections {

    /** 한 항목: 제목, 설명, 고치는 화면 주소(없으면 저장소 파일), 그 링크 이름, 지금 값을 보일 사이트 설정 키. */
    record Section(String title, String description, String link, String linkLabel, List<String> keys) {
    }

    static final List<Section> ALL = List.of(
            new Section("메뉴바", "오른쪽 사이드바의 메뉴. 한 줄에 하나: 게시판 코드, \"이름 | 링크\", \"# 그룹\". "
                    + "비우면 읽을 수 있는 게시판 전부를 그룹별로 보입니다. 관리자 \"메뉴 관리\"는 관리자 화면 왼쪽 메뉴용입니다.",
                    "/admin/settings", "사이트 설정", List.of("site.menu")),
            new Section("첫 화면 배치", "첫 화면 왼쪽·오른쪽 칸에 둘 위젯(recent = 최근 글, 또는 게시판 코드). 둘 다 비우면 기본 첫 화면.",
                    "/admin/settings", "사이트 설정", List.of("home.left", "home.right")),
            new Section("바닥글", "맨 윗줄(끝에 현재 접속자 수), 링크 줄, 글자 줄.",
                    "/admin/settings", "사이트 설정", List.of("footer.top", "footer.links", "footer.text")),
            new Section("머리글 배너", "로고 오른쪽의 작은 배너(위치 HEADER_SMALL, 234×60)와 큰 배너(HEADER_LARGE, 468×60). 배너 그룹에서 위치를 고릅니다.",
                    "/admin/banner-groups", "배너 그룹", List.of()),
            new Section("출석체크", "사용 여부와 포인트·보너스는 출석체크 화면, 방식(greeting 덕담, rps 가위바위보)은 사이트 설정에서 라디오 버튼으로. "
                    + "사이드바에는 아이콘으로 보입니다(메뉴바를 쓰면 숨으니 메뉴바에 \"출석체크 | /attendance\").",
                    "/admin/attendance", "출석체크", List.of("attendance.enabled", "attendance.mode")),
            new Section("로고·색·글자·사이드바 폭", "2cpu-custom 저장소의 파일: 로고 custom/static/site-ui/2cpu-logo.jpg, 색(#336699)·글자 13px·사이드바 170px "
                    + "custom/static/site-ui/custom.css, 머리글·사이드바·바닥글 custom/templates/fragments/. 바꾸면 다시 빌드해 올립니다.",
                    null, null, List.of()));

    private TwoCpuAdminSections() {
    }
}
