package com.javaboard.sites.twocpu;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 사이드바의 바로가기(custom/templates/fragments/quick-icons.html)는 javaboard의 것에 이름표(title)만 더한 것입니다. javaboard에 바로가기가
 * 늘거나 바뀌면 여기서 실패하니, 이 저장소의 조각에도 옮기고 이름표를 답니다.
 */
class TwoCpuShortcutsTest {

    private static final String FRAGMENT = "templates/fragments/quick-icons.html";
    private static final Pattern LINK = Pattern.compile("(?s)<a .*?</a>");
    private static final Pattern NAMED = Pattern.compile("(?s)<a [^>]* title=\"([^\"]+)\".*<span>\\1</span>.*");

    @Test
    void theCoresShortcutsAreAllHereWithTheirNamesAsTitles() throws IOException {
        var core = row(new ClassPathResource(FRAGMENT).getContentAsString(StandardCharsets.UTF_8));
        var ours = row(Files.readString(Path.of("custom", FRAGMENT)));
        assertThat(links(core)).isNotEmpty();
        assertThat(links(ours)).allSatisfy(link -> assertThat(link).matches(NAMED))
                .extracting(link -> link.replaceFirst(" title=\"[^\"]*\"", "")).containsSubsequence(links(core));
        assertThat(ours).as("when each of them shows").startsWith(core.substring(0, core.indexOf("<a ")));
    }

    /** 맨 위 설명글을 뺀 조각. */
    private static String row(String fragment) {
        return fragment.substring(fragment.indexOf("<th:block th:fragment="));
    }

    private static List<String> links(String row) {
        return LINK.matcher(row).results().map(MatchResult::group).toList();
    }
}
