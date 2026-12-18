# AGENTS.md — 2cpu-custom 작업 규칙

2cpu 사이트 전용 저장소입니다. 코어는 옆 폴더의 javaboard(`../javaboard` 또는 `JAVABOARD_DIR`)이고, 이 저장소와 합쳐 빌드합니다.

- **javaboard는 고치지 않습니다.** 2cpu 전용 화면·설정·확장은 모두 이 저장소에 둡니다. 모든 사이트에 쓸모 있는 수정만 javaboard에 따로 제안합니다.
- 화면: `custom/templates/`(javaboard `src/main/resources/templates`와 같은 경로, 바꿀 파일만), `custom/static/site-ui/`. javaboard의 화면 규칙(CSP: 인라인 script·style·`style=""`·`on*=""`·외부 CDN 금지, `th:src`·`th:href`, `<html lang="ko" th:lang="${@siteLanguage.tag()}">`)을 그대로 지킵니다. 관리자 화면은 바꿀 수 없습니다.
- 설정: `custom/application.yml`(비밀값 금지, 비밀값은 `.env`·서버 환경변수).
- Java: `src/main/java/com/javaboard/sites/twocpu/`. javaboard의 확장 지점(인터페이스 빈, 이벤트)에 새 클래스를 더합니다. 시각·쿼리·감사 로그 등 코드 규칙은 javaboard의 `AGENTS.md`를 따릅니다.
- DB: `src/main/resources/db/migration/`에 `V1000__`부터. 적용된 마이그레이션은 고치지 않습니다.
- 확인: `./gradlew build`(javaboard와 함께 컴파일). 화면은 브라우저 콘솔에 CSP 오류가 없는지 봅니다. `.env`를 불러온 셸에서 테스트를 돌리지 않습니다.
- 자세한 내용: javaboard `DEVELOPMENT.md`.
