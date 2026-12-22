package com.javaboard.sites.twocpu;

import com.javaboard.support.AllScreensBrowserTestSupport;
import com.javaboard.support.BrowserTest;

/**
 * 코어와 합친 모든 화면을 2cpu 테마로 PC와 휴대폰 폭에서 엽니다: 옆으로 밀림, 스크립트 오류·CSP 위반, 이름 없는
 * 버튼·입력 칸·사진이 있으면 실패(javaboard {@code AllScreensBrowserTestSupport}). 새 화면은 저절로 들어갑니다.
 */
@BrowserTest
class TwoCpuAllScreensBrowserTest extends AllScreensBrowserTestSupport {
}
