# 2cpu-custom

2cpu 사이트 전용 저장소입니다. 코어인 [javaboard](https://github.com/2cpukr/javaboard)는 원본 그대로 두고(보안 패치 등 업데이트를 그대로 받음), 2cpu에만 필요한 화면(UX)·설정·새 기능(쇼핑몰 등)·관리자 메뉴와 그 화면은 모두 여기에 둡니다. 실제 사이트는 두 저장소를 합쳐 한 jar로 빌드합니다. 코어를 고치는 것은 javaboard와 결별(fork)하는 것이라 하지 않습니다.

다른 사이트도 이 저장소를 복사해 이름만 바꾸면 같은 방식으로 자기 사이트 저장소를 만들 수 있습니다. 자세한 규칙은 javaboard의 `DEVELOPMENT.md` "4. 내 사이트 관리 방법"에 있습니다.

## 폴더

```text
2cpu-custom/
├── custom/
│   ├── application.yml       ← 2cpu 설정 값(javaboard application.yml 위에 얹힘, 비밀값 금지)
│   ├── templates/            ← 바꿀 화면만 javaboard src/main/resources/templates 와 같은 경로로
│   └── static/site-ui/       ← custom.css, 로고 등(주소 /site-ui/...)
├── custom/templates/admin/twocpu/              ← 2cpu 관리자 메뉴의 화면(javaboard에 없는 새 이름만)
├── custom/templates/admin/site-brand.html      ← 관리자 화면 왼쪽 위·관리자 로그인 화면의 로고(javaboard AdminBrand)
├── src/main/java/com/javaboard/sites/twocpu/   ← 새 기능·관리자 메뉴(@AdminMenu 컨트롤러)·확장
├── src/main/resources/db/migration/            ← 2cpu 전용 마이그레이션 V1000__ 부터(필요할 때만)
└── src/test/                                   ← 합친 화면 테스트(메모리 H2 DB)
```

- 같은 경로의 화면 파일은 javaboard 기본 파일 대신 쓰이고, 없는 파일은 기본 파일을 씁니다. 관리자 화면은 바꿀 수 없습니다(넣어도 무시됨).
- 화면·설정을 `src/main/resources/templates`, `static`, `application.yml`에 두면 빌드가 실패합니다. 꼭 `custom/`에 둡니다.
- 관리자 메뉴: 컨트롤러에 `@AdminMenu`·`@AdminPage`를 붙이면 관리자 사이드바와 권한 설정에 메뉴가 생깁니다(예: "CUSTOM 관리", `admin/TwoCpuAdminController`).
- 감사 로그: 사이트 화면의 관리자 변경은 `TWOCPU_` 작업 종류를 `AuditActionSource` 빈으로 더해 코어와 같은 감사 로그에 남깁니다(AGENTS.md, javaboard DEVELOPMENT.md "감사 로그 작업 종류").
- 사이트 이름·메뉴·게시판처럼 관리자 화면에서 정하는 값은 DB에 있으므로 관리자 화면에서 바꿉니다.
- 비밀값(DB 비밀번호, 키, 토큰)은 `.env`(git 제외)나 서버 환경변수에만 둡니다. 변수 이름은 javaboard의 `.env.bak`을 봅니다.

## 2cpu 화면과 관리자 설정

어디에서 무엇을 바꾸는지는 [MANUAL.md](MANUAL.md)(2cpu 관리자 매뉴얼)에 있습니다. 아래 설정은 모두 javaboard 기본 설정(사이트 설정·배너 그룹·출석체크)이고, 관리자 > **CUSTOM 관리**에는 2cpu에만 있는 항목만 둡니다. 요약:

- 오른쪽 메뉴바: 사이트 설정 `site.menu`(비우면 읽을 수 있는 게시판 전부를 그룹별로). 관리자 "메뉴 관리"는 관리자 화면 왼쪽 메뉴용입니다.
- 사이드바: 로그인 버튼 하나(회원가입은 로그인 화면에서), 로그인 뒤 프로필 카드(레벨, 다음 줄 닉네임, 로그인 아이디는 안 보임, 관리자 포털·로그아웃 아이콘), 출석체크 아이콘 줄, 메뉴바(휴대폰은 접혀 있고 머리글 오른쪽의 메뉴 아이콘으로 엶, 로그인도 그 옆 아이콘). 폭 200px. javaboard 사이드바 부품(`fragments/sidebar-parts`)을 그대로 쓰고 배치(`sidebar.html`)와 이름 줄(`profile-name.html`)만 바꿈.
- 게시판 위 같은 그룹 게시판 버튼 줄은 넓은 화면에서 숨김(메뉴바가 있으니). 휴대폰은 메뉴바가 안 보여 그대로.
- 휴대폰: 본문이 머리글 바로 아래에서 시작합니다. 머리글 오른쪽에 로그인(방문자) 또는 쪽지·알림(회원)과 메뉴 아이콘이 있고, 메뉴를 열면 프로필 카드(마이페이지·로그아웃)·바로가기·게시판·"사이트 정보"(약관·회사 정보, 누를 때 받아 옴)가 나옵니다. 바닥글은 휴대폰 쪽에 넣지 않고, 게시판 이름 줄은 버튼 줄과 겹쳐 화면에서 뺍니다. 이 구성은 javaboard 기본(0.1.14-beta부터)이라 조각(`fragments/header-actions`, `sidebar-parts :: siteInfo`)과 CSS를 그대로 쓰고, 여기에는 2cpu만의 차이(로그인 버튼 숨김, 사이트 정보 첫 줄 모양)만 둡니다.
- 첫 화면: `home.left`·`home.right`. 머리글 배너: 배너 그룹 위치 "머리글 작은/큰 배너". 바닥글: `footer.top`·`footer.links`·`footer.text`.
- 출석체크: 관리자 > 출석체크, 방식 `attendance.mode`(라디오 버튼).
- 로고·색(사이트 테마 `flowbite-2cpu`, javaboard 색 변수 `--brand-*`·`--jb-*`)·사이드바 폭은 이 저장소의 `custom/` 파일. 위쪽 메뉴·검색창은 두지 않습니다(부하 줄임). 부품 모양(카드·표·배지·버튼·페이지 번호·입력칸·메뉴)은 Flowbite(MIT) 기본 컴포넌트 모양을 `custom.css`에 CSS로 옮긴 것(배치는 javaboard 그대로, flowbite.js 안 씀). 대표 색 버튼(글쓰기·댓글 등록·로그인 등)은 다른 버튼과 똑같이 흰 바탕·회색 테두리·검정 글자입니다(눈부시지 않게, 고른 탭만 옅은 파란 바탕). 관리자 화면도 이 테마의 색(로고 파란색)을 따릅니다(javaboard가 `custom.css`의 `[data-theme="flowbite-2cpu"] { --변수 }` 값만 읽어 감). 이 색·모양은 사이트 테마 "Flowbite 2cpu"로, 관리자 사이트 설정의 "사이트 테마"에서 javaboard 테마들과 함께 고릅니다(`custom/application.yml`의 `javaboard.site.themes`).

## 빌드와 실행

javaboard를 옆 폴더에 받습니다(다른 곳이면 환경변수 `JAVABOARD_DIR`로 알려 줌).

```text
src/
├── javaboard/      ← git clone https://github.com/2cpukr/javaboard.git
└── 2cpu-custom/    ← 이 저장소
```

```bash
./gradlew bootJar
```

- 결과물: `build/libs/2cpu-javaboard.jar` (javaboard + 2cpu-custom). 운영 서버에는 javaboard jar 대신 이것을 올립니다(javaboard `INSTALL.md` "8", "10").
- 개발 중 실행: `./gradlew bootRun`(이 폴더의 `.env`만 읽음, PostgreSQL 필요). javaboard 폴더에 만든 `.env`가 있으면 이 폴더로 옮기고(`mv ../javaboard/.env .env && chmod 600 .env`) javaboard 폴더의 `.env`는 지웁니다(비밀번호 사본이 두 곳에 남지 않게). `.env`는 `.gitignore`에 있어 git에 올라가지 않습니다.
- Java 25가 필요하고, Spring Boot 버전은 javaboard의 `build.gradle`에서 읽어 맞춥니다.
- 기동 로그의 `Custom screens from the jar (custom/)` 줄에 덮어쓴 화면이 나옵니다. 2cpu 운영 서버에는 외부 화면 폴더(`JAVABOARD_CUSTOM_DIR`)를 두지 않습니다: 그 폴더가 jar보다 먼저 읽혀 테스트한 화면과 달라집니다.
- 테스트: `./gradlew test`(또는 `build`). javaboard와 합친 앱을 메모리 H2 DB로 띄워 머리글·사이드바·바닥글·게시판·로그인 화면과 CUSTOM 관리 메뉴를 확인합니다. `.env`를 불러온 셸에서는 돌리지 않습니다(실제 DB를 가리키면 테스트가 멈춤).

## 업데이트

1. javaboard 폴더에서 업데이트 전 위치를 적고 `git pull`.
2. 이 폴더에서 `git pull`, `./gradlew test bootJar`(테스트가 통과해야 함), 새 jar 배포. **테스트를 통과한 jar만 올립니다**(`bootJar`만 돌리면 javaboard와 맞지 않는 조합도 만들어짐). 테스트는 합친 화면을 끝까지 그려 보므로 javaboard 조각 이름이 바뀐 것도 잡습니다(javaboard docs/review 02 R02).
3. 덮어쓴 화면의 원본이 바뀌었는지 javaboard 폴더에서 확인하고 옮깁니다.

```bash
scripts/custom-changes.sh "$(cat ../javaboard-before-update.txt)" ../2cpu-custom/custom
```

## Pull Request

PR 규칙은 [CONTRIBUTING.md](CONTRIBUTING.md)에 있습니다. 2cpu만의 화면·설정·기능은 이 저장소로, 다른 사이트도 쓸 만한 것은 [javaboard](https://github.com/2cpukr/javaboard)로 보냅니다(javaboard의 [CONTRIBUTING.md](https://github.com/2cpukr/javaboard/blob/main/CONTRIBUTING.md)).
