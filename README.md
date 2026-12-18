# 2cpu-custom

2cpu 사이트 전용 저장소입니다. 코어인 [javaboard](https://github.com/2cpukr/javaboard)는 원본 그대로 두고(보안 패치 등 업데이트를 그대로 받음), 2cpu에만 필요한 화면(UX)·설정·새 기능(쇼핑몰 등)·관리자 메뉴와 그 화면은 모두 여기에 둡니다. 실제 사이트는 두 저장소를 합쳐 한 jar로 빌드합니다. 코어를 고치는 것은 javaboard와 결별(fork)하는 것이라 하지 않습니다.

다른 사이트도 이 저장소를 복사해 이름만 바꾸면 같은 방식으로 자기 사이트 저장소를 만들 수 있습니다. 자세한 규칙은 javaboard의 `DEVELOPMENT.md` "4. 내 사이트 관리 방법"에 있습니다.

## 폴더

```text
2cpu-custom/
├── custom/
│   ├── application.yml       ← 2cpu 설정 값(javaboard application.yml 위에 얹힘, 비밀값 금지)
│   ├── templates/            ← 바꿀 화면만 javaboard src/main/resources/templates 와 같은 경로로
│   └── static/site-ui/       ← custom.css, custom.js, 로고 등(주소 /site-ui/...)
├── custom/templates/admin/twocpu/              ← 2cpu 관리자 메뉴의 화면(javaboard에 없는 새 이름만)
├── src/main/java/com/javaboard/sites/twocpu/   ← 새 기능·관리자 메뉴(@AdminMenu 컨트롤러)·확장
└── src/main/resources/db/migration/            ← 2cpu 전용 마이그레이션 V1000__ 부터(필요할 때만)
```

- 같은 경로의 화면 파일은 javaboard 기본 파일 대신 쓰이고, 없는 파일은 기본 파일을 씁니다. 관리자 화면은 바꿀 수 없습니다(넣어도 무시됨).
- 화면·설정을 `src/main/resources/templates`, `static`, `application.yml`에 두면 빌드가 실패합니다. 꼭 `custom/`에 둡니다.
- 관리자 메뉴: 컨트롤러에 `@AdminMenu`·`@AdminPage`를 붙이면 관리자 사이드바와 권한 설정에 메뉴가 생깁니다(예: "2cpu 관리", `admin/TwoCpuAdminController`).
- 사이트 이름·메뉴·게시판처럼 관리자 화면에서 정하는 값은 DB에 있으므로 관리자 화면에서 바꿉니다.
- 비밀값(DB 비밀번호, 키, 토큰)은 `.env`(git 제외)나 서버 환경변수에만 둡니다. 변수 이름은 javaboard의 `.env.bak`을 봅니다.

## 2cpu 화면과 관리자 설정

- 머리글: 왼쪽 로고, 그 오른쪽 작은 배너·큰 배너 자리. 관리자 > 배너 그룹에서 표시 위치 "머리글 작은 배너"·"머리글 큰 배너"인 그룹을 만들고 배너를 넣습니다(약 234×60, 468×60).
- 오른쪽: 로그인 상자, 그 아래 메뉴바. 관리자 > 사이트 설정 "사이트" 그룹의 `site.menu`(javaboard 기능)에 한 줄에 하나씩, 위에서부터 순서대로 씁니다. 게시판은 게시판 코드(`free`), 출석체크 같은 부가기능·외부 주소는 `이름 | 링크`(`출석체크 | /attendance`), 그룹은 `# 그룹 이름` 줄 아래에 둡니다. 적지 않은 게시판은 메뉴바에 보이지 않습니다(게시판은 그대로). 비우면 기본 게시판 메뉴.
- 첫 화면: 두 칸. "게시판" 그룹의 `home.left`, `home.right`(javaboard 기능)에 한 줄에 하나씩 `recent`(전체 최근 글) 또는 게시판 코드(그 게시판의 첫 화면 위젯이 켜져 있어야 함). 둘 다 비우면 기본 첫 화면.
- 위쪽 메뉴·검색창은 두지 않습니다(부하 줄임, 검색 위치는 나중에). 글자는 예전 2cpu처럼 작게(`html` 13px).
- 바닥글(예전 2cpu 모양): 관리자 > 사이트 설정 "사이트" 그룹(javaboard 기능)에서 바꿉니다. `footer.top`(맨 윗줄 항목, 한 줄에 하나: "처음 오시는 분을 위한 안내 | /boards/notice/1"처럼 "이름 | 링크"면 링크, "제휴 및 광고 문의(…)"처럼 그냥 글자면 글자), `footer.links`(약관 뒤에 더할 링크 "이름 | 링크": 책임한계와법적고지, 이메일주소무단수집거부), `footer.text`(아래 회사 정보·무단 사용 금지 문구). 맨 윗줄 끝에 현재 접속자 수. 포인트 정책 링크는 뺌.
- 설정은 저장 뒤 최대 1분 안에 반영됩니다.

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
- 기동 로그의 `Custom screens from the jar (custom/)` 줄에 덮어쓴 화면이 나옵니다.

## 업데이트

1. javaboard 폴더에서 업데이트 전 위치를 적고 `git pull`.
2. 이 폴더에서 `git pull`, `./gradlew bootJar`, 새 jar 배포.
3. 덮어쓴 화면의 원본이 바뀌었는지 javaboard 폴더에서 확인하고 옮깁니다.

```bash
scripts/custom-changes.sh "$(cat ../javaboard-before-update.txt)" ../2cpu-custom/custom
```

## Pull Request

PR 규칙은 [CONTRIBUTING.md](CONTRIBUTING.md)에 있습니다. 2cpu만의 화면·설정·기능은 이 저장소로, 다른 사이트도 쓸 만한 것은 [javaboard](https://github.com/2cpukr/javaboard)로 보냅니다(javaboard의 [CONTRIBUTING.md](https://github.com/2cpukr/javaboard/blob/main/CONTRIBUTING.md)).
