package com.javaboard.sites.twocpu.legacy;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 변환기가 한 일: 항목마다 옮긴 수·건너뛴 수와 운영자가 볼 안내(옮기지 못한 게시판, 겹친 닉네임 등).
 * 개인정보(이메일, 비밀번호)는 적지 않고 아이디·게시판 이름 같은 공개된 값만 적습니다.
 */
public final class LegacyReport {

    private final Map<String, Long> counts = new LinkedHashMap<>();
    private final List<String> notes = new ArrayList<>();

    public synchronized void add(String item, long amount) {
        counts.merge(item, amount, Long::sum);
    }

    public synchronized void note(String text) {
        notes.add(text);
    }

    public synchronized long count(String item) {
        return counts.getOrDefault(item, 0L);
    }

    public synchronized List<String> notes() {
        return List.copyOf(notes);
    }

    /** 감사 로그 상세용 짧은 요약(수만). */
    public synchronized String summary() {
        var text = new StringBuilder();
        counts.forEach((item, amount) -> text.append(text.isEmpty() ? "" : ", ").append(item).append('=').append(amount));
        return text.toString();
    }

    public synchronized String describe() {
        var text = new StringBuilder("옛 2cpu.co.kr 변환 결과\n");
        counts.forEach((item, amount) -> text.append("  ").append(item).append(": ").append(amount).append('\n'));
        if (!notes.isEmpty()) {
            text.append("안내\n");
            notes.forEach(note -> text.append("  - ").append(note).append('\n'));
        }
        return text.toString();
    }
}
