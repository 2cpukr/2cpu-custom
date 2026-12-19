package com.javaboard.sites.twocpu.admin;

import java.util.List;

/**
 * CUSTOM 관리 화면(/admin/twocpu-home)에 모아 보이는 2cpu에만 있는 관리 항목. 메뉴바·첫 화면·바닥글·머리글 배너·출석체크처럼
 * javaboard(코어) 설정은 여기 두지 않고 코어 관리자 화면(사이트 설정 등)에서 고칩니다(사용자 결정 2026-12-19). 2cpu만의 설정이나
 * 기능이 생기면 이 목록에 한 줄 더합니다: 값은 그 화면에서 고치고, 여기서는 설명과 그 화면 링크만 보입니다.
 */
final class TwoCpuAdminSections {

    /** 한 항목: 제목, 설명, 고치는 화면 주소(없으면 저장소 파일), 그 링크 이름. */
    record Section(String title, String description, String link, String linkLabel) {
    }

    static final List<Section> ALL = List.of(
            new Section("로고·색·글자·사이드바 폭", "2cpu-custom 저장소의 파일: 로고 custom/static/site-ui/2cpu-logo.jpg, 색과 Flowbite 모양(사이트 테마 flowbite-2cpu, #336699; 사이트 설정 > 사이트 테마에서 고름)·글자 13px(넓은 화면만)·사이드바 170px "
                    + "custom/static/site-ui/custom.css, 머리글·사이드바·바닥글 custom/templates/fragments/. 바꾸면 다시 빌드해 올립니다.",
                    null, null));

    private TwoCpuAdminSections() {
    }
}
