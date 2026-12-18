package com.javaboard.sites.twocpu.layout;

import com.javaboard.dto.board.BoardMenu;
import com.javaboard.repository.settings.SiteSettingRepository;
import com.javaboard.service.board.BoardHomeService;
import com.javaboard.service.settings.CachedSetting;
import com.javaboard.service.settings.SiteSettingDefinition;
import com.javaboard.service.settings.SiteSettingDefinitions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 2cpu 화면 배치(관리자 > 사이트 설정 > "2cpu" 그룹):
 * <ul>
 *   <li>{@value #MENU}: 오른쪽 메뉴바. 한 줄에 하나, 위에서부터 순서대로. 게시판은 게시판 코드({@code free}),
 *   부가기능·외부 주소는 {@code 이름 | 링크}({@code 출석체크 | /attendance}). 적지 않은 게시판은 메뉴바에 보이지 않고,
 *   보는 사람이 읽을 수 없는 게시판도 보이지 않습니다. 비우면 javaboard 기본 게시판 메뉴.</li>
 *   <li>{@value #HOME_LEFT}, {@value #HOME_RIGHT}: 첫 화면 왼쪽·오른쪽 칸의 최근 글 위젯. 한 줄에 하나, {@code recent}(전체 최근 글)
 *   또는 게시판 코드(그 게시판이 첫 화면 위젯으로 켜져 있어야 함). 둘 다 비우면 javaboard 기본 첫 화면.</li>
 * </ul>
 * 값은 메모리에 두고 읽으므로 쿼리가 늘지 않습니다(저장 뒤 최대 설정 캐시 시간만큼 늦게 반영).
 */
@Component("twocpuLayout")
public class TwoCpuLayout implements SiteSettingDefinitions {

    static final String MENU = "twocpu.menu";
    static final String HOME_LEFT = "twocpu.home_left";
    static final String HOME_RIGHT = "twocpu.home_right";
    static final String RECENT = "recent";
    private static final Pattern CODE = Pattern.compile("[A-Za-z0-9_-]{1,50}");
    private static final Pattern LINK = Pattern.compile("(/[^\\s]*|https?://[^\\s]+)");

    private final CachedSetting<List<String>> menu;
    private final CachedSetting<List<String>> homeLeft;
    private final CachedSetting<List<String>> homeRight;

    public TwoCpuLayout(SiteSettingRepository settings,
                        @Value("${javaboard.board.settings-cache-ttl:60s}") Duration ttl) {
        this.menu = new CachedSetting<>(settings, MENU, value -> Optional.of(lines(value)), List.of(), ttl);
        this.homeLeft = new CachedSetting<>(settings, HOME_LEFT, value -> Optional.of(lines(value)), List.of(RECENT), ttl);
        this.homeRight = new CachedSetting<>(settings, HOME_RIGHT, value -> Optional.of(lines(value)), List.of(), ttl);
    }

    @Override
    public String settingGroup() {
        return "2cpu";
    }

    @Override
    public List<SiteSettingDefinition> siteSettings() {
        return List.of(
                lines(MENU, "", "오른쪽 메뉴바(한 줄에 하나, 위에서부터 순서대로): 게시판 코드, 또는 \"이름 | 링크\"(예: 출석체크 | /attendance). 비우면 기본 게시판 메뉴", true),
                lines(HOME_LEFT, RECENT, "첫 화면 왼쪽 칸(한 줄에 하나): recent(전체 최근 글) 또는 게시판 코드", false),
                lines(HOME_RIGHT, "", "첫 화면 오른쪽 칸(한 줄에 하나): recent 또는 게시판 코드. 왼쪽·오른쪽 모두 비우면 기본 첫 화면", false));
    }

    private static SiteSettingDefinition lines(String key, String defaultValue, String description, boolean links) {
        return new SiteSettingDefinition(key, "STRING", defaultValue, description,
                value -> valid(value, links) ? Optional.of(String.join("\n", lines(value))) : Optional.empty(),
                links ? "줄마다 게시판 코드나 \"이름 | 링크\"(링크는 /로 시작하거나 http(s):// 주소)를 쓰세요."
                        : "줄마다 recent나 게시판 코드를 쓰세요.");
    }

    private static boolean valid(String value, boolean links) {
        for (var line : lines(value)) {
            var bar = line.indexOf('|');
            if (bar < 0 ? !CODE.matcher(line).matches()
                    : !links || line.substring(0, bar).isBlank() || !LINK.matcher(line.substring(bar + 1).strip()).matches()) {
                return false;
            }
        }
        return true;
    }

    private static List<String> lines(String value) {
        return value == null ? List.of() : value.lines().map(String::strip).filter(line -> !line.isEmpty()).toList();
    }

    /** 메뉴바 한 칸: 이름과 주소({@code board}: 게시판 코드, 링크면 null). */
    public record MenuLink(String name, String href, String board) {
    }

    /** 메뉴바 칸들. 설정이 비어 있으면 null(기본 게시판 메뉴를 씀). */
    public List<MenuLink> menu(List<BoardMenu> siteBoards) {
        var lines = menu.get();
        if (lines.isEmpty()) {
            return null;
        }
        var boards = new LinkedHashMap<String, BoardMenu.Item>();
        siteBoards.forEach(group -> group.boards().forEach(board -> boards.put(board.code(), board)));
        var links = new ArrayList<MenuLink>();
        for (var line : lines) {
            var bar = line.indexOf('|');
            if (bar >= 0) {
                links.add(new MenuLink(line.substring(0, bar).strip(), line.substring(bar + 1).strip(), null));
            } else if (boards.containsKey(line)) {
                var board = boards.get(line);
                links.add(new MenuLink(board.name(), "/boards/" + board.code(), board.code()));
            }
        }
        return links;
    }

    /** 첫 화면 한 칸의 위젯: 전체 최근 글이면 {@code recent}, 아니면 게시판 위젯. */
    public record Cell(boolean recent, BoardHomeService.Widget widget) {
    }

    /** 첫 화면 두 칸(왼쪽, 오른쪽). 설정이 둘 다 비어 있으면 null(기본 첫 화면). */
    public List<List<Cell>> home(BoardHomeService.Home home) {
        var left = homeLeft.get();
        var right = homeRight.get();
        if (left.isEmpty() && right.isEmpty()) {
            return null;
        }
        var widgets = new LinkedHashMap<String, BoardHomeService.Widget>();
        home.groups().forEach(group -> group.widgets().forEach(widget -> widgets.put(widget.board().code(), widget)));
        return List.of(cells(left, widgets), cells(right, widgets));
    }

    private static List<Cell> cells(List<String> lines, LinkedHashMap<String, BoardHomeService.Widget> widgets) {
        var cells = new ArrayList<Cell>();
        for (var line : lines) {
            if (RECENT.equals(line)) {
                cells.add(new Cell(true, null));
            } else if (widgets.containsKey(line)) {
                cells.add(new Cell(false, widgets.get(line)));
            }
        }
        return cells;
    }
}
