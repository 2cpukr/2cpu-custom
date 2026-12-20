# Pull Request 규칙 (2cpu-custom)

이 저장소는 2cpu 사이트 전용 **사이트 저장소**입니다. 코어는 [javaboard](https://github.com/2cpukr/javaboard)이고, 둘을 합쳐 빌드합니다. 보낼 곳과 공통 규칙은 javaboard의 [CONTRIBUTING.md](https://github.com/2cpukr/javaboard/blob/main/CONTRIBUTING.md)를 따르고, 이 저장소에는 아래를 더합니다.

## 1. 이 저장소로 보내는 것

- 2cpu만의 화면(`custom/templates/`, `custom/static/site-ui/`)과 설정(`custom/application.yml`, 비밀값 제외)
- 2cpu만의 새 기능(Java `src/main/java/com/javaboard/sites/twocpu/`), 2cpu 관리자 메뉴(`@AdminMenu`, 메뉴 키 `twocpu-`)와 그 화면(`custom/templates/admin/twocpu/`)
- 그 기능의 마이그레이션(`src/main/resources/db/migration/V1000__`부터, 테이블 이름 `twocpu_`로 시작)

다른 사이트도 쓸 만한 기능, 버그 수정, 확장 지점은 javaboard로 보냅니다. javaboard 코어 파일은 이 작업에서 고치지 않습니다(고치는 것은 javaboard와 결별하는 것). 필요한 확장 지점이 없으면 javaboard에 먼저 PR을 보내고, 이 PR 설명에 그 링크를 적습니다.

## 2. 지킬 것

- [AGENTS.md](AGENTS.md)의 규칙(개인정보 최소 수집, 시간대, CSP, 쿼리는 쓰는 칸만 등).
- `src/main/resources/templates`, `static`, `application.yml`, `config`, `custom`에는 아무것도 두지 않습니다(빌드 실패).
- 적용된 마이그레이션은 고치지 않습니다.
- 이 폴더에서 `./gradlew build`로 javaboard와 함께 컴파일되고 테스트(`src/test/java`, 메모리 H2 DB)가 통과하는지 확인합니다. 화면은 합친 jar를 띄워 브라우저 콘솔에 CSP 오류가 없는지 봅니다.
- `.env`(이 폴더에 둠, git 제외), 비밀번호·키·토큰의 실제 값은 넣지 않습니다.

## 3. PR 설명

PR을 열면 [.github/pull_request_template.md](.github/pull_request_template.md)의 칸이 나옵니다. 무엇을 왜, 어떻게 확인했는지(화면이면 사진), 함께 가야 하는 javaboard PR을 적습니다.

## 4. 라이선스

보내 주신 기여는 이 저장소와 같은 [Apache License 2.0](LICENSE)으로 배포됩니다(라이선스 5조). 2cpu 로고·이름은 라이선스에 들어가지 않습니다(README "라이선스").
