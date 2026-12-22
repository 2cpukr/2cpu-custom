#!/bin/sh
# update-build.sh로 만든 새 버전으로 사이트를 바꿉니다: 점검 화면, 멈춤, 백업, 교체, 켜기, 기동 확인. 설치된 사이트가 없으면 처음 설치합니다.
# 하는 일은 모두 javaboard의 update-switch.sh에 있습니다(javaboard INSTALL.md 10.1). javaboard가 ../javaboard가 아니면
# 환경변수 JAVABOARD_DIR로 알려 줍니다.
set -eu
cd "$(dirname "$0")"
core=${JAVABOARD_DIR:-../javaboard}
if [ ! -x "$core/update-switch.sh" ]; then
    echo "$core/update-switch.sh가 없습니다. javaboard를 옆 폴더에 받거나(git pull) JAVABOARD_DIR로 위치를 알려 주세요." >&2
    exit 1
fi
JAVABOARD_SITE_DIR=$(pwd) exec "$core/update-switch.sh"
