-- 옛 2cpu.co.kr(그누보드4) 데이터를 옮길 때 옛 번호와 새 번호를 잇는 표(변환기 com.javaboard.sites.twocpu.legacy).
-- kind: MEMBER(옛 mb_id), BOARD(옛 bo_table), ARTICLE·COMMENT(옛 "bo_table/wr_id").
-- 변환기를 다시 돌리면 이미 옮긴 행을 건너뛰고, 옛 글 주소(/bbs/board.php?bo_table=..&wr_id=..)를 새 글로 넘길 때 읽습니다.
CREATE TABLE twocpu_legacy_ids (
    kind VARCHAR(10) NOT NULL,
    legacy_key VARCHAR(300) NOT NULL,
    new_id BIGINT NOT NULL,
    PRIMARY KEY (kind, legacy_key)
);
