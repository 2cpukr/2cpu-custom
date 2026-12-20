package com.javaboard.sites.twocpu.legacy;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 옛 본문 HTML을 글자로 바꿉니다(1단계: 텍스트 글로 옮김). 줄을 나누는 태그는 줄바꿈으로, 링크는 "글자 (주소)"로 남기고
 * 나머지 태그·스크립트·스타일은 지웁니다. 화면은 javaboard가 글자를 이스케이프해 보이므로 여기서 HTML을 믿지 않습니다.
 */
public final class LegacyText {

    private static final Pattern DROP = Pattern.compile("(?is)<(script|style|head|title)\\b.*?</\\1\\s*>|<!--.*?-->");
    private static final Pattern LINK = Pattern.compile("(?is)<a\\b[^>]*?href\\s*=\\s*[\"']?([^\"'\\s>]+)[^>]*>(.*?)</a\\s*>");
    private static final Pattern IMAGE = Pattern.compile("(?is)<img\\b[^>]*?src\\s*=\\s*[\"']?([^\"'\\s>]+)[^>]*>");
    private static final Pattern BREAK = Pattern.compile("(?i)<br\\s*/?>|</?(p|div|li|tr|h[1-6]|blockquote|pre|table)\\b[^>]*>");
    private static final Pattern TAG = Pattern.compile("(?s)<[^>]*>");
    private static final Pattern ENTITY = Pattern.compile("&(#x[0-9a-fA-F]+|#[0-9]+|[a-zA-Z]+);");
    private static final Pattern BLANK_LINES = Pattern.compile("\n[ \t]*(\n[ \t]*){2,}");
    private static final Map<String, String> NAMED = Map.of("nbsp", " ", "amp", "&", "lt", "<", "gt", ">",
            "quot", "\"", "apos", "'", "middot", "·", "hellip", "…", "copy", "©");

    private LegacyText() {
    }

    /** {@code html}이 참이면 HTML 본문(그누보드 wr_option html1·html2), 아니면 이미 글자(엔티티만 풂). */
    public static String of(String body, boolean html) {
        if (body == null || body.isEmpty()) {
            return "";
        }
        var text = body.replace("\r\n", "\n").replace('\r', '\n');
        if (html) {
            text = DROP.matcher(text).replaceAll("");
            text = LINK.matcher(text).replaceAll(match -> Matcher.quoteReplacement(link(match.group(2), match.group(1))));
            text = IMAGE.matcher(text).replaceAll(match -> Matcher.quoteReplacement("\n[그림] " + match.group(1) + "\n"));
            text = text.replace("\n", " ");
            text = BREAK.matcher(text).replaceAll("\n");
            text = TAG.matcher(text).replaceAll("");
        }
        text = entities(text);
        text = BLANK_LINES.matcher(text).replaceAll("\n\n");
        return text.strip();
    }

    /** 제목·이름처럼 한 줄 글자: 태그를 지우고 엔티티를 풀고 줄바꿈을 공백으로. */
    public static String line(String value) {
        if (value == null) {
            return "";
        }
        return entities(TAG.matcher(value).replaceAll("")).replaceAll("[\\r\\n\\t]+", " ").strip();
    }

    private static String link(String label, String href) {
        var text = TAG.matcher(label).replaceAll("").strip();
        if (text.isEmpty() || text.equals(href)) {
            return href;
        }
        return text + " (" + href + ")";
    }

    private static String entities(String text) {
        return ENTITY.matcher(text).replaceAll(match -> Matcher.quoteReplacement(entity(match.group(1), match.group())));
    }

    private static String entity(String name, String whole) {
        try {
            if (name.startsWith("#x") || name.startsWith("#X")) {
                return Character.toString(Integer.parseInt(name.substring(2), 16));
            }
            if (name.startsWith("#")) {
                return Character.toString(Integer.parseInt(name.substring(1)));
            }
        } catch (IllegalArgumentException wrong) {
            return whole;
        }
        return NAMED.getOrDefault(name.toLowerCase(java.util.Locale.ROOT), whole);
    }
}
