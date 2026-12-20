package com.javaboard.sites.twocpu.legacy;

import com.javaboard.domain.board.ReplyPath;

/**
 * 그누보드4 답글 위치({@code wr_reply}: 단계마다 글자 하나, {@code A}~{@code Z}, 내림차순 게시판은 {@code Z}부터)를
 * javaboard {@link ReplyPath}(단계마다 36진수 두 글자)로 바꿉니다. 글자 순서가 그대로 숫자 순서가 되어 옛 목록 순서가
 * 유지되고, 그 뒤에 새로 단 답글은 javaboard가 다음 번호를 줍니다.
 */
final class LegacyReplyPath {

    private LegacyReplyPath() {
    }

    static String of(String wrReply) {
        if (wrReply == null || wrReply.isEmpty()) {
            return ReplyPath.ROOT;
        }
        var path = new StringBuilder();
        int depth = Math.min(wrReply.length(), ReplyPath.MAX_DEPTH);
        for (int i = 0; i < depth; i++) {
            int index = Math.max(0, Math.min(ReplyPath.MAX_CHILDREN - 1, wrReply.charAt(i) - 'A'));
            var segment = Integer.toString(index, 36);
            path.append(segment.length() == 1 ? "0" : "").append(segment);
        }
        return path.toString();
    }
}
