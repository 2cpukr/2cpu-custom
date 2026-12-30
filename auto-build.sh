#!/bin/sh
# 새 코드를 GitHub에서 받아(두 폴더 모두 git pull) 빌드까지 합니다. cron에 넣어 쓰고, 켜져 있는 사이트는 바꾸지 않습니다.
# 바꾸는 것은 운영자가 정해 ./update-switch.sh로 합니다.
# 하는 일은 모두 javaboard의 auto-build.sh에 있습니다(javaboard INSTALL.md 8.0). javaboard가 ../javaboard가 아니면
# 환경변수 JAVABOARD_DIR로 알려 줍니다.
set -eu
cd "$(dirname "$0")"
core=${JAVABOARD_DIR:-../javaboard}
if [ ! -x "$core/auto-build.sh" ]; then
    echo "$core/auto-build.sh가 없습니다. javaboard를 옆 폴더에 받거나(git pull) JAVABOARD_DIR로 위치를 알려 주세요." >&2
    exit 1
fi
JAVABOARD_SITE_DIR=$(pwd) exec "$core/auto-build.sh" "$@"
