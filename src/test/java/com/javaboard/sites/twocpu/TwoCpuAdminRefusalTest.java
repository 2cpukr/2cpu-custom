package com.javaboard.sites.twocpu;

import com.javaboard.support.AdminRefusalTestSupport;

/**
 * 2cpu 전용 메뉴까지 모든 관리자 주소가 회원, 해제된 관리자, 그 메뉴를 맡지 않은 관리자에게 403으로 막히는지 봅니다
 * (javaboard {@code AdminRefusalTestSupport}). 새 관리자 화면·API도 저절로 확인되므로 따로 쓰지 않습니다.
 */
class TwoCpuAdminRefusalTest extends AdminRefusalTestSupport {
}
