package com.javaboard.sites.twocpu.admin;

import com.javaboard.controller.admin.AdminPage;
import com.javaboard.security.menu.AdminMenu;
import org.springframework.http.MediaType;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 2cpu 전용 관리자 메뉴의 예시. {@code @AdminMenu}를 붙이면 javaboard 관리자 사이드바와 권한 설정에 메뉴가 생기고
 * (OTP·메뉴 권한 검사도 javaboard 메뉴와 같음), {@code @AdminPage}면 관리자 레이아웃에 필요한 값이 들어갑니다.
 * 화면은 custom/templates/admin/twocpu/home.html(javaboard에 없는 새 이름의 관리자 화면만 jar에서 쓸 수 있음).
 * 메뉴 키는 다른 메뉴와 겹치지 않게 twocpu- 로 시작합니다. 관리자 사이드바는 /admin/{메뉴 키}로 연결하므로 메뉴의 첫 화면 주소는
 * 꼭 /admin/ + 메뉴 키입니다.
 */
@AdminMenu(value = TwoCpuAdminController.MENU, label = "2cpu 관리", group = "사이트", order = 900,
        icon = "M8.25 3v1.5M4.5 8.25H3m18 0h-1.5M4.5 12H3m18 0h-1.5m-15 3.75H3m18 0h-1.5M8.25 19.5V21M12 3v1.5m0 15V21m3.75-18v1.5m0 15V21m-9-1.5h10.5a2.25 2.25 0 0 0 2.25-2.25V6.75a2.25 2.25 0 0 0-2.25-2.25H6.75A2.25 2.25 0 0 0 4.5 6.75v10.5a2.25 2.25 0 0 0 2.25 2.25Zm.75-12h9v9h-9v-9Z")
@AdminPage
public class TwoCpuAdminController {

    static final String MENU = "twocpu-home";

    @GetMapping(value = "/admin/" + MENU, produces = MediaType.TEXT_HTML_VALUE)
    public String home(Model model) {
        model.addAttribute("siteName", "2cpu");
        return "admin/twocpu/home";
    }
}
