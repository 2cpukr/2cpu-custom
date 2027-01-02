package com.javaboard.sites.twocpu.spot;

import com.javaboard.controller.admin.banner.BannerSlotPageController;
import com.javaboard.security.menu.AdminMenuAccess;
import com.javaboard.service.banner.BannerGroupAdminService;
import org.springframework.stereotype.Component;

/** 광고가 안 나오거나 못 파는 까닭을 고치는 관리자 화면. */
@Component
class SpotFix {

    static final String NO_ACCOUNT = "입금 계좌 없음";

    private final AdminMenuAccess access;

    SpotFix(AdminMenuAccess access) {
        this.access = access;
    }

    /** @return 고칠 화면이 없거나 이 관리자가 열 수 없으면 {@code null} */
    String href(String why, Long groupId) {
        return switch (why) {
            case NO_ACCOUNT -> on("settings", "#setting-" + SpotSettings.ACCOUNT_KEY);
            case "위치 꺼짐", "앞 배너에 가려짐", SpotPlaces.ONE_ONLY -> on(BannerSlotPageController.MENU, "");
            case "그룹 꺼짐", "그룹 시작 전", "그룹 기간 끝남", "나올 곳 없음" -> on(BannerGroupAdminService.MENU, "#group-" + groupId);
            default -> null;
        };
    }

    private String on(String menu, String at) {
        return access.canRead(menu) ? "/admin/" + menu + at : null;
    }
}
