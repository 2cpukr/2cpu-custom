package com.javaboard.sites.twocpu.admin;

import com.javaboard.controller.admin.AdminPage;
import com.javaboard.dto.settings.SiteSettingResponse;
import com.javaboard.security.menu.AdminMenu;
import com.javaboard.service.settings.SiteSettingService;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.MediaType;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * CUSTOM 관리(사이트 저장소 메뉴): 2cpu용으로 쓰는 관리 항목(TwoCpuAdminSections)을 한 화면에 모아 지금 값과 고치는 화면을 보입니다.
 * {@code @AdminMenu}로 javaboard 관리자 사이드바와 권한 설정에 메뉴가 생기고(OTP·메뉴 권한 검사도 같음),
 * {@code @AdminPage}로 관리자 레이아웃 값이 들어갑니다. 화면은 custom/templates/admin/twocpu/home.html.
 * 메뉴 키는 다른 메뉴와 겹치지 않게 twocpu- 로 시작합니다. 관리자 사이드바는 /admin/{메뉴 키}로 연결하므로 메뉴의 첫 화면 주소는
 * 꼭 /admin/ + 메뉴 키입니다.
 */
@AdminMenu(value = TwoCpuAdminController.MENU, label = "CUSTOM 관리", group = "사이트", order = 900,
        icon = "M8.25 3v1.5M4.5 8.25H3m18 0h-1.5M4.5 12H3m18 0h-1.5m-15 3.75H3m18 0h-1.5M8.25 19.5V21M12 3v1.5m0 15V21m3.75-18v1.5m0 15V21m-9-1.5h10.5a2.25 2.25 0 0 0 2.25-2.25V6.75a2.25 2.25 0 0 0-2.25-2.25H6.75A2.25 2.25 0 0 0 4.5 6.75v10.5a2.25 2.25 0 0 0 2.25 2.25Zm.75-12h9v9h-9v-9Z")
@AdminPage
public class TwoCpuAdminController {

    static final String MENU = "twocpu-home";

    private final SiteSettingService settings;

    public TwoCpuAdminController(SiteSettingService settings) {
        this.settings = settings;
    }

    @GetMapping(value = "/admin/" + MENU, produces = MediaType.TEXT_HTML_VALUE)
    public String home(Model model) {
        Map<String, String> values = settings.findAll().stream()
                .filter(setting -> setting.settingValue() != null)
                .collect(Collectors.toMap(SiteSettingResponse::settingKey, SiteSettingResponse::settingValue, (a, b) -> a));
        model.addAttribute("sections", TwoCpuAdminSections.ALL);
        model.addAttribute("values", values);
        return "admin/twocpu/home";
    }
}
