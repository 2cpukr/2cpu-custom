# AGENTS.md — 2cpu-custom 작업 규칙

2cpu 사이트 전용 저장소입니다. 코어는 옆 폴더의 javaboard(`../javaboard` 또는 `JAVABOARD_DIR`)이고, 이 저장소와 합쳐 빌드합니다.

## 0. 어디서 고치나
- **javaboard(코어)는 고치지 않습니다.** 코어를 고치는 것은 javaboard와 결별(fork)하는 것이라 보안 패치 같은 업데이트를 받기 어려워집니다. 2cpu를 위한 화면·설정, 쇼핑몰 같은 새 기능, 2cpu 전용 관리자 메뉴와 그 화면은 **모두 이 저장소**에서 만듭니다.
- 필요한 확장 지점이 코어에 없어 이 저장소만으로 안 되면, 코어를 직접 고치지 말고 멈추고 사용자에게 알립니다(모든 사이트에 쓸모 있는 확장 지점을 javaboard에 따로 제안).
- 모든 사이트에 쓸모 있는 버그 수정·기능만 javaboard에 따로 제안합니다.

## 1. 무엇을 어디에
- 화면: `custom/templates/`(javaboard `src/main/resources/templates`와 같은 경로, 바꿀 파일만), `custom/static/site-ui/`. 기본 관리자 화면은 바꿀 수 없습니다.
- 설정: `custom/application.yml`(비밀값 금지, 비밀값은 `.env`·서버 환경변수).
- 새 기능(Java): `src/main/java/com/javaboard/sites/twocpu/`(엔티티·리포지토리·서비스·컨트롤러). javaboard의 확장 지점(인터페이스 빈, 이벤트)에는 새 클래스를 더해 붙습니다. javaboard의 다른 기능은 공개된 서비스 메서드로만 씁니다.
- 관리자 메뉴: 컨트롤러에 `@AdminMenu`(메뉴 키 `twocpu-`로 시작, 이름·아이콘·그룹·순서)와 `@AdminPage`. 메뉴 첫 화면 주소는 꼭 `/admin/<메뉴 키>`(관리자 사이드바가 그 주소로 연결, 예: 메뉴 키 `twocpu-shop`이면 `/admin/twocpu-shop`), 그 밖의 화면은 `/admin/twocpu-.../...`, API는 `/api/admin/twocpu/...`. 화면은 `custom/templates/admin/twocpu/<화면>.html`(javaboard에 없는 새 이름만, 틀은 `admin/layout`). 관리자 화면 로고는 javaboard가 정한 자리 `custom/templates/admin/site-brand.html`(조각 `brand(dark)`).
- 감사 로그: 사이트 화면에서 바꾼 것은 코어와 같은 감사 로그에 남깁니다. 작업 종류는 `admin/TwoCpuAuditAction` 같은 enum으로 `com.javaboard.domain.audit.AuditActionType`을 구현하고(이름은 `TWOCPU_`로 시작, 60자 이하, 보안 작업 불가), `com.javaboard.service.audit.AuditActionSource` 빈으로 등록한 뒤 `AuditRecorder.recordAdminAction(작업, 대상 id, 상세)`를 업무와 같은 트랜잭션에서 부릅니다(javaboard `DEVELOPMENT.md` "감사 로그 작업 종류"). 설정 값·개인정보는 상세에 쓰지 않습니다.
- DB: `src/main/resources/db/migration/`에 `V1000__`부터. 테이블 이름은 `twocpu_`로 시작. 적용된 마이그레이션은 고치지 않습니다.
- 옛 2cpu.co.kr 변환기(`sites/twocpu/legacy`)는 코어 표(`users`, `user_profiles`, `member_bios`, `articles`, `article_comments`)에 칸 이름을 적은 SQL로 넣습니다. javaboard에 새 마이그레이션이 들어오면 `LegacyImportWebTest`를 돌려 칸이 맞는지 확인하고, 틀리면 변환기의 SQL을 고칩니다(코어는 고치지 않음).
- `src/main/resources/templates`, `static`, `application.yml`, `config`, `custom`에는 아무것도 두지 않습니다(빌드 실패, 코어 화면·설정을 가림).

## 2. 지킬 규칙
- 화면 모양(UX: 색, 크기, 배치, 부품 모양)을 바꿀 때는 코드를 반영하기 전에 시안(바뀐 화면 사진, 가능하면 전후 비교)을 먼저 보여 주고 승인을 받습니다. 여러 테마·화면에 걸치면 대표 화면을 테마별로 보여 줍니다.
- 개발 원칙: 운영에 필요한 최소한의 정보만 수집하고, 사용자의 개인정보와 사생활을 존중하는 방향으로 개발합니다. 새 칸·기록·로그·통계를 더할 때는 꼭 필요한지, 얼마나 보관하는지, 누가 볼 수 있는지 먼저 따집니다.
- javaboard `AGENTS.md`의 코드 규칙을 그대로 지킵니다: 시각은 `Instant.now()`·`LocalDate.now(zone)`(서버 시간대 금지), `@GeneratedValue(IDENTITY)`와 방언 종속 문법 금지, 목록 쿼리는 쓰는 칸만, 한 클래스에 한 책임, 관리자 변경은 감사 로그와 같은 트랜잭션, 비밀값은 코드·문서·로그에 쓰지 않음.
- 화면 규칙(CSP): 인라인 `<script>`·`<style>`, `style=""`·`on*=""` 속성, 외부 CDN 금지. 정적 파일은 `th:src`·`th:href`. 전체 페이지는 `<html lang="ko" th:lang="${@siteLanguage.tag()}">`. 사이트 CSS는 javaboard 기본 화면에 쓰인 Tailwind 클래스만 있으니 새 모양은 `custom/static/site-ui/custom.css`에, 관리자 화면은 기본 관리자 화면에 쓰인 클래스만 씁니다. `CustomTemplatePolicyTest`가 javaboard와 같은 규칙(`TemplatePolicy`)으로 `custom/`을 검사합니다.
- 확인: `./gradlew build`(javaboard와 함께 컴파일하고 테스트까지 돎). 테스트는 `src/test/java`(메모리 H2 DB, javaboard의 `com.javaboard.support.WebIntegrationTest` 상속(javaboard testFixtures), 클래스마다 다른 아이디)에 두고, 코어 조각·모델 값에 기대는 화면을 바꾸면 `TwoCpuScreensWebTest`에 검사를 더합니다. 실제 DB를 가리키면 javaboard의 `support/TestDatabaseGuard`가 멈춥니다(`src/test/resources/META-INF/spring.factories`). 브라우저 콘솔의 스크립트 오류·CSP 위반은 `TwoCpuScreensBrowserTest`가 봅니다(첫 화면·로그인·회원가입·관리자 로그인을 PC와 휴대폰 폭으로 엶, CI에서는 늘 돌고 내 컴퓨터에서는 처음 한 번 `./gradlew playwrightInstall` 뒤 `JAVABOARD_BROWSER_TESTS=true ./gradlew test --tests '*BrowserTest'`). 모든 화면은 `TwoCpuAllScreensBrowserTest`가 저절로 열어 보고, 번호가 있어야 열리는 새 화면은 테스트를 따로 더합니다. `.env`를 불러온 셸에서 테스트를 돌리지 않습니다.
- 분류마다 개선사항 확인: 코드를 바꾼 작업은 끝내기 전에 기능·성능·화면·보안·데이터마다 빠진 테스트와 고칠 점을 살펴(javaboard `docs/TEST_SCENARIOS.md` "다섯 분류"의 물음), 범위 안의 것은 고치고 나머지는 제안합니다. PR 본문과 결과 요약에 분류마다 한 줄씩 적습니다(없으면 "없음"). 기능이 아닌 새 테스트는 `gradle/test-groups.properties`의 그 분류에 더하고, 방문자에게 여는 새 주소는 `TwoCpuVisitorAccessTest`에 더합니다. 관리자 메뉴의 권한 확인(회원·메뉴 없는 관리자는 403)은 `TwoCpuAdminRefusalTest`가 모든 관리자 주소를 저절로 보므로 따로 쓰지 않습니다.
- javaboard 버전은 고정하지 않고 옆 폴더의 javaboard(main)를 씁니다. 언제 `git pull`할지는 운영자가 정하고, 배포 때 두 저장소의 커밋을 적어 둡니다.
- 자세한 내용: javaboard `DEVELOPMENT.md` "4"·"7".
