package com.javaboard.sites.twocpu.legacy;

/**
 * 변환 단계 하나(회원, 글·댓글 ...). {@link LegacyImportComponent} 빈으로 더하면 {@link LegacyImporter}가
 * {@link #order()} 순서로 부릅니다(새 단계는 클래스만 더함). 다시 돌려도 이미 옮긴 행은 {@link LegacyIds}로 건너뜁니다.
 */
public interface LegacyImportStep {

    /** 작을수록 먼저(회원 100, 글·댓글 200 ...). */
    int order();

    /** 옛 DB를 읽기만 하고 옮길 것과 수를 보고합니다({@code mode=report}). */
    void report(LegacyImportContext context);

    /** 옮깁니다({@code mode=import}). */
    void run(LegacyImportContext context);
}
