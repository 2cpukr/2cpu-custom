#!/bin/sh
# 사이트가 켜져 있는 동안 새 버전을 만듭니다: 받은 코드 확인, 테스트, jar 빌드, 기동 캐시. 두 폴더에서 git pull 한 뒤 실행합니다.
# 하는 일은 모두 javaboard의 update-build.sh에 있습니다(javaboard INSTALL.md 10.1). javaboard가 ../javaboard가 아니면
# 환경변수 JAVABOARD_DIR로 알려 줍니다. 코드 확인에서 멈추면 내용을 보고 --anyway를 붙여 그대로 빌드할 수 있습니다.
set -eu
cd "$(dirname "$0")"
core=${JAVABOARD_DIR:-../javaboard}
if [ ! -x "$core/update-build.sh" ]; then
    echo "$core/update-build.sh가 없습니다. javaboard를 옆 폴더에 받거나(git pull) JAVABOARD_DIR로 위치를 알려 주세요." >&2
    exit 1
fi
JAVABOARD_BUILD_TASKS="test bootJar" JAVABOARD_SITE_DIR=$(pwd) exec "$core/update-build.sh" "$@"
