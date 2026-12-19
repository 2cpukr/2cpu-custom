# 2cpu 관리자 매뉴얼

2cpu 화면을 관리자 화면 어디에서 바꾸는지 모았습니다. 1~6은 javaboard(코어) 기본 설정이라 모든 사이트에 있고, javaboard [관리자 매뉴얼](https://github.com/2cpukr/javaboard/tree/main/manual)에도 같은 설명이 있습니다. 관리자 > **CUSTOM 관리**(`/admin/twocpu-home`)에는 2cpu에만 있는 항목(지금은 7의 저장소 파일 안내)만 둡니다. 설정은 저장 뒤 최대 1분 안에 사이트에 반영됩니다.

> 관리자 > **메뉴 관리**는 관리자 화면 왼쪽 메뉴(관리자 사이드바)의 순서·그룹을 바꾸는 곳입니다. 사이트 오른쪽 메뉴바와는 관계없습니다.

## 1. 오른쪽 메뉴바

- 어디서: 관리자 > 사이트 설정 > "사이트" 그룹의 `site.menu`.
- **비어 있으면**: 보는 사람이 읽을 수 있는 게시판 전부를 게시판 그룹별로 보여 줍니다(기본 메뉴, 예: "일반 게시판 / 자유게시판·장터"). 게시판 그룹·순서는 관리자 > 게시판 그룹·게시판에서 정합니다.
- **값을 넣으면**: 적은 줄만 위에서부터 순서대로 보입니다. 한 줄에 하나씩:
  - 게시판: 게시판 코드(예: `free`). 읽을 수 없는 사람에게는 안 보입니다.
  - 부가기능·외부 주소: `이름 | 링크`(예: `출석체크 | /attendance`, `https://...`).
  - 그룹 제목: `# 그룹 이름` 줄. 그 아래 줄들이 그 그룹에 묶입니다.
- 적지 않은 게시판은 메뉴바에서만 빠지고 게시판은 그대로 있습니다.
- 메뉴바에 값을 넣으면 사이드바의 출석체크 아이콘은 숨으니, 출석체크도 메뉴바에 `출석체크 | /attendance`로 넣습니다.
- 휴대폰에서는 메뉴바가 접혀 있고 사이드바의 "메뉴" 버튼을 누르면 펼쳐집니다(넓은 화면은 늘 보임).

예:

```text
# 게시판
free
market
# 부가기능
출석체크 | /attendance
```

## 2. 사이드바 아이콘 줄

- 로그인 상자 아래 작은 아이콘 버튼 줄입니다. 지금은 출석체크(달력 아이콘) 하나이고, 출석체크가 켜져 있고 메뉴바(`site.menu`)가 비어 있을 때 보입니다.
- 다른 기능 아이콘은 화면 파일로 더합니다(javaboard `fragments/quick-icons.html`, 2cpu만 바꾸려면 `custom/templates/fragments/quick-icons.html`에 복사해 고침).

## 3. 첫 화면 배치

- 어디서: 관리자 > 사이트 설정 > "게시판" 그룹의 `home.left`(왼쪽 칸), `home.right`(오른쪽 칸).
- 한 줄에 하나씩 위에서부터: `recent`(전체 최근 글) 또는 게시판 코드(그 게시판의 첫 화면 위젯이 켜져 있어야 함).
- 둘 다 비우면 기본 첫 화면(최근 글, 그 아래 게시판 그룹별 위젯).

## 4. 머리글 배너

- 로고 오른쪽 작은 배너(약 234×60)와 큰 배너(약 468×60).
- 어디서: 관리자 > 배너 그룹에서 표시 위치 "머리글 작은 배너"(HEADER_SMALL)·"머리글 큰 배너"(HEADER_LARGE)인 그룹을 만들고, 관리자 > 배너에서 배너를 넣습니다.

## 5. 바닥글

- 어디서: 관리자 > 사이트 설정 > "사이트" 그룹.
- `footer.top`: 맨 윗줄 항목, 한 줄에 하나. `이름 | 링크`면 링크(예: `처음 오시는 분을 위한 안내 | /boards/notice/1`), 그냥 글자면 글자. 줄 끝에 현재 접속자 수가 붙습니다.
- `footer.links`: 바닥글 링크 전부(약관·개인정보처리방침·이메일무단수집거부 포함, 한 줄에 `이름 | 링크`, `**이름**`은 굵게, 빈 줄은 다음 줄로).
- `footer.text`: 아래 회사 정보·문구, 한 줄에 하나.

## 6. 출석체크

- 어디서: 관리자 > 출석체크(사용 여부, 덕담 포인트·보너스, 출석 목록)와 관리자 > 사이트 설정 > "출석체크" 그룹.
- 방식 `attendance.mode`: 설정 수정 창에서 라디오 버튼으로 고릅니다. `greeting`(덕담 글자수 맞히기) 또는 `rps`(가위바위보). 가위바위보 포인트·보너스·문구는 같은 그룹의 `attendance.rps.*`.

## 7. 저장소 파일로 바꾸는 것

관리자 화면이 아니라 이 저장소(2cpu-custom)의 파일을 고치고 다시 빌드해 올립니다.

- 로고: `custom/static/site-ui/2cpu-logo.jpg`(사이트 머리글과 관리자 화면 왼쪽 위·관리자 로그인 화면이 함께 씀). 관리자 화면 로고 모양: `custom/templates/admin/site-brand.html`
- 색(로고 파란색 #2e66d0)과 Flowbite 모양: 사이트 테마 "Flowbite 2cpu"(`flowbite-2cpu`, `custom.css`의 `[data-theme="flowbite-2cpu"]`). 관리자 > 사이트 설정 > 사이트 기본의 "사이트 테마"에서 javaboard 테마(기본, daisyUI, Flowbite, TailAdmin)와 함께 고를 수 있고, 처음 값은 이 테마(`custom/application.yml`의 `javaboard.site.default-theme`)
- 글자 크기(넓은 화면만 15px, 휴대폰은 기본 크기), 오른쪽 사이드바 폭(200px), 게시판 위 같은 그룹 게시판 버튼 줄 숨김(넓은 화면만, 휴대폰은 메뉴바가 접혀 있어 그대로 둠), 가위바위보 버튼 색: `custom/static/site-ui/custom.css`
- 머리글·사이드바 배치·바닥글 모양: `custom/templates/fragments/header.html`, `sidebar.html`(javaboard 사이드바 부품의 순서), `footer.html`(링크 목록은 javaboard `footer-links`). 프로필 카드 이름 줄(레벨 다음 줄에 닉네임, 로그인 아이디는 안 보임): `profile-name.html`. 로그인 상자의 흰 상자 없앰: `custom.css`
- CUSTOM 관리 화면 항목: `src/main/java/com/javaboard/sites/twocpu/admin/TwoCpuAdminSections.java`
