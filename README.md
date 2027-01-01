# 2cpu-custom

2cpu 사이트 전용 저장소입니다. 코어인 [javaboard](https://github.com/2cpukr/javaboard)는 원본 그대로 두고(보안 패치 등 업데이트를 그대로 받음), 2cpu에만 필요한 화면(UX)·설정·새 기능(쇼핑몰 등)·관리자 메뉴와 그 화면은 모두 여기에 둡니다. 실제 사이트는 두 저장소를 합쳐 한 jar로 빌드합니다. 코어를 고치는 것은 javaboard와 결별(fork)하는 것이라 하지 않습니다.

다른 사이트도 이 저장소를 복사해 이름만 바꾸면 같은 방식으로 자기 사이트 저장소를 만들 수 있습니다. 자세한 규칙은 javaboard의 `DEVELOPMENT.md` "4. 내 사이트 관리 방법"에 있습니다.

## 폴더

```text
2cpu-custom/
├── update-build.sh, update-switch.sh        ← 켜기와 업데이트(아래 "켜기", "업데이트")
├── auto-build.sh                            ← 새 코드를 스스로 받아 빌드(cron용, 아래 "업데이트")
├── custom/
│   ├── application.yml       ← 2cpu 설정 값(javaboard application.yml 위에 얹힘, 비밀값 금지)
│   ├── templates/            ← 바꿀 화면만 javaboard src/main/resources/templates 와 같은 경로로
│   └── static/site-ui/       ← custom.css, 로고 등(주소 /site-ui/...)
├── custom/templates/admin/twocpu/              ← 2cpu 관리자 메뉴를 만들면 그 화면(javaboard에 없는 새 이름만, 지금은 없음)
├── custom/templates/admin/site-brand.html      ← 관리자 화면 왼쪽 위·관리자 로그인 화면의 로고(javaboard AdminBrand)
├── src/main/java/com/javaboard/sites/twocpu/   ← 새 기능·관리자 메뉴(@AdminMenu 컨트롤러)·확장(지금은 옛 DB 변환기 legacy/)
├── src/main/resources/db/migration/            ← 2cpu 전용 마이그레이션 V1000__ 부터(필요할 때만)
└── src/test/                                   ← 합친 화면 테스트(메모리 H2 DB)
```

- 같은 경로의 화면 파일은 javaboard 기본 파일 대신 쓰이고, 없는 파일은 기본 파일을 씁니다. 관리자 화면은 바꿀 수 없습니다(넣어도 무시됨).
- 화면·설정을 `src/main/resources/templates`, `static`, `application.yml`에 두면 빌드가 실패합니다. 꼭 `custom/`에 둡니다.
- 관리자 메뉴: 컨트롤러에 `@AdminMenu`·`@AdminPage`를 붙이면 관리자 사이드바와 권한 설정에 메뉴가 생깁니다(지금은 "장터 판매자" `twocpu-sellers`, "장터 토큰" `twocpu-tokens`).
- 감사 로그: 사이트 화면의 관리자 변경은 `TWOCPU_` 작업 종류를 `AuditActionSource` 빈으로 더해 코어와 같은 감사 로그에 남깁니다(AGENTS.md, javaboard DEVELOPMENT.md "감사 로그 작업 종류").
- 사이트 이름·메뉴·게시판처럼 관리자 화면에서 정하는 값은 DB에 있으므로 관리자 화면에서 바꿉니다.
- 옛 2cpu.co.kr 데이터 옮기기: 변환기(`sites/twocpu/legacy`, 마이그레이션 V1000 옛 번호 표, V1003 옮긴 때)와 옛 글 주소 넘기기. 쓰는 법은 [MANUAL.md](MANUAL.md) "8".
- 장터 토큰: 판매자가 계좌로 돈을 보내 사고 장터 글값을 포인트 대신 내는 것(`sites/twocpu/token`, 마이그레이션 V1001). 입금은 페이싱크 웹훅으로 저절로 처리하고, 쓰지 않으면 관리자가 확인합니다. 규칙과 켜는 법은 [MANUAL.md](MANUAL.md) "9".
- 장터 판매자: 회원이 `/seller`에서 신청하면 관리자가 승인해 판매자 그룹에 넣는 것(`sites/twocpu/seller`, 마이그레이션 V1002). [MANUAL.md](MANUAL.md) "10".
- 비밀값(DB 비밀번호, 키, 토큰)은 `.env`(git 제외)나 서버 환경변수에만 둡니다. 변수 이름은 javaboard의 `.env.bak`을 봅니다. 2cpu에만 있는 것은 `TWOCPU_PAYSYNC_WEBHOOK_SECRET`(MANUAL.md "9")과 `TWOCPU_LEGACY_...`(MANUAL.md "8")입니다.

## 2cpu 화면과 관리자 설정

어디에서 무엇을 바꾸는지는 [MANUAL.md](MANUAL.md)(2cpu 관리자 매뉴얼)에 있습니다. 메뉴바(`site.menu`)·첫 화면(`home.rows`)·머리글 배너·바닥글·출석체크는 모두 javaboard 기본 설정입니다. 이 저장소가 바꾸는 것은 로고, 사이트 테마 "2cpu-custom-01"(처음 값)·"Flowbite 2cpu"(색·부품 모양, 관리자 화면 색도 따름), 사이드바 배치·폭, 머리글·바닥글 모양뿐이고 배치와 동작은 javaboard 그대로입니다. 위쪽 메뉴·검색창은 두지 않습니다(부하 줄임).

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
- 개발 중 실행: `./gradlew bootRun`(이 폴더의 `.env`만 읽음, PostgreSQL 필요). javaboard 폴더에 만든 `.env`가 있으면 이 폴더로 옮기고(`mv ../javaboard/.env .env && chmod 600 .env`) javaboard 폴더의 `.env`는 지웁니다(비밀번호 사본이 두 곳에 남지 않게). `.env`는 `.gitignore`에 있어 git에 올라가지 않습니다. 첫 관리자도 이 폴더에서 `./create-admin.sh`로 만들고, 만든 뒤에는 이 폴더와 javaboard 폴더의 `create-admin.sh`를 지웁니다(javaboard `INSTALL.md` "6", 지워도 업데이트는 그대로 됨).
- Java 25가 필요하고, Spring Boot 버전은 javaboard의 `build.gradle`에서 읽어 맞춥니다.
- 기동 로그의 `Custom screens from the jar (custom/)` 줄에 덮어쓴 화면이 나옵니다. 2cpu 운영 서버에는 외부 화면 폴더(`JAVABOARD_CUSTOM_DIR`)를 두지 않습니다: 그 폴더가 jar보다 먼저 읽혀 테스트한 화면과 달라집니다.
- 테스트: `./gradlew test`(또는 `build`). javaboard와 합친 앱을 메모리 H2 DB로 띄워 머리글·사이드바·바닥글·게시판·로그인 화면과 관리자 화면 로고를 확인합니다. `.env`를 불러온 셸에서는 돌리지 않습니다(실제 DB를 가리키면 테스트가 멈춤). 테스트의 비밀번호 해시는 빠른 비용 4(javaboard `CheapPasswordHashing`)로, 운영과 같은 방식이지만 시간이 덜 듭니다. GitHub에서는 PR마다, main에 올릴 때, 그리고 매일 한 번 javaboard main을 옆에 받아 `./gradlew build`를 돌립니다(`.github/workflows/tests.yml`, 매일 돌리는 것은 javaboard 변경이 사이트를 깨는지 배포 전에 보려고). 실행 요약에 기능·성능·화면·보안·데이터 분류별 결과가 나옵니다(`gradle/test-groups.properties`). 문서(`*.md`)만 바꾼 PR은 테스트를 건너뜁니다(건너뛴 작업은 통과로 쳐서 필수 검사로 두어도 머지가 막히지 않음).

## 켜기

DB와 이 폴더의 `.env`를 준비한 뒤(javaboard `INSTALL.md` "3", "4") `./update-build.sh`, `./update-switch.sh`를 차례로 실행합니다. `sudo` 없이 이 폴더에서 자기 계정으로 켜지고, 창을 닫아도 계속 켜져 있습니다. 끄기는 `./update-switch.sh --stop`, 다시 켜기는 `./update-switch.sh --start`입니다. 켜 둔 `bootRun`은 먼저 끕니다. 쓰는 jar·로그·DB 백업은 `run/`에 있습니다(git 제외). 자세한 것은 javaboard `INSTALL.md` "8.0".

## 업데이트

새 코드를 서버가 스스로 받아 빌드까지 해 두게 하려면 cron에 `./auto-build.sh`를 넣습니다(javaboard `INSTALL.md` "8.0" 자동으로 받고 빌드하기). 그러면 운영자는 바꿀 때 `./update-switch.sh`만 실행합니다. 손으로 할 때는 다음 순서입니다.

1. javaboard 폴더에서 업데이트 전 위치를 적고 `git pull`.
2. 이 폴더에서 `git pull` 뒤 `./update-build.sh`(두 폴더의 코드를 GitHub와 견주어 보고, 사이트가 켜져 있는 동안 jar 빌드, 기동 캐시), 끝나면 `./update-switch.sh`(멈춤, DB 백업, 교체, 켜기). 서버 관리자가 `/opt/javaboard`에 올린 사이트면 같은 명령이 그쪽을 바꾸고, 처음 한 번 권한 설정이 필요합니다(javaboard `INSTALL.md` "10.1"). PR 없이 들어온 코드 같은 것이 있으면 빌드 전에 멈추고, 보고 나서 그대로 빌드하려면 `--anyway`를 붙입니다. 하는 일은 옆 폴더 javaboard의 같은 이름 스크립트에 있습니다. **GitHub 테스트를 통과한 코드만 올립니다**: 빌드할 때 테스트는 따로 돌리지 않고 GitHub의 결과를 보며, 실패한 코드면 멈춥니다. 두 저장소를 함께 최신 main으로 받아야 GitHub가 시험한 조합입니다(한쪽만 `git pull`하면 맞지 않을 수 있음). 이 테스트는 합친 화면을 끝까지 그려 보므로 javaboard 조각 이름이 바뀐 것도 잡습니다(javaboard docs/review 02 R02).
3. 덮어쓴 화면의 원본이 바뀌었는지 javaboard 폴더에서 확인하고 옮깁니다.

```bash
scripts/custom-changes.sh "$(cat ../javaboard-before-update.txt)" ../2cpu-custom/custom
```

## Pull Request

PR 규칙은 [CONTRIBUTING.md](CONTRIBUTING.md)에 있습니다. 2cpu만의 화면·설정·기능은 이 저장소로, 다른 사이트도 쓸 만한 것은 [javaboard](https://github.com/2cpukr/javaboard)로 보냅니다(javaboard의 [CONTRIBUTING.md](https://github.com/2cpukr/javaboard/blob/main/CONTRIBUTING.md)).

## 라이선스

이 저장소의 코드(Java, 템플릿, CSS, 설정, 문서)는 [Apache License 2.0](LICENSE)으로 배포됩니다. 다른 사이트를 만들 때 예시로 복사·수정·재배포해도 됩니다. 재배포할 때는 라이선스 사본을 함께 두고, 고친 파일에는 고쳤다는 표시를 남깁니다.

- **2cpu 로고·이름·브랜드는 라이선스에 들어가지 않습니다.** 로고 그림(`custom/static/site-ui/2cpu-logo.svg`, 링크 미리보기용 `share-picture.png`)과 "2cpu"·"2cpu.co.kr" 이름은 2cpu의 것이라, 이 저장소를 바탕으로 다른 사이트를 만들면 자기 로고와 이름으로 바꿔 씁니다(Apache License 2.0 6조: 상표 사용 허락 없음).
- 함께 빌드하는 [javaboard](https://github.com/2cpukr/javaboard)도 Apache License 2.0이고, 합친 jar에 들어가는 라이브러리의 라이선스는 javaboard [docs/LICENSES.md](https://github.com/2cpukr/javaboard/blob/main/docs/LICENSES.md)에 있습니다. 이 저장소가 더하는 라이브러리는 옛 DB 변환기용 MariaDB Connector/J(LGPL-2.1)뿐입니다.
- 보내 주신 기여는 같은 Apache License 2.0으로 배포됩니다(라이선스 5조).
