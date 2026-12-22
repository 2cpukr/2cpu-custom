#!/bin/sh
# update-build.sh로 만든 새 버전으로 사이트를 켭니다(켜져 있으면 백업하고 바꿔 켬). 이 폴더에서 이 계정으로 켜며 sudo는 필요 없습니다.
#   ./update-switch.sh, 끄기 --stop, 다시 켜기 --start, 백업 없이 --no-backup
# 하는 일은 모두 javaboard의 update-switch.sh에 있습니다(javaboard INSTALL.md 8.0). javaboard가 ../javaboard가 아니면
# 환경변수 JAVABOARD_DIR로 알려 줍니다.
set -eu
cd "$(dirname "$0")"
core=${JAVABOARD_DIR:-../javaboard}
if [ ! -x "$core/update-switch.sh" ]; then
    echo "$core/update-switch.sh가 없습니다. javaboard를 옆 폴더에 받거나(git pull) JAVABOARD_DIR로 위치를 알려 주세요." >&2
    exit 1
fi
JAVABOARD_SITE_DIR=$(pwd) exec "$core/update-switch.sh" "$@"
