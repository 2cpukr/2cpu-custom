#!/bin/sh
# 첫 최고 관리자를 만듭니다: 이 터미널에서 아이디·닉네임·비밀번호를 묻습니다(이 폴더의 .env가 가리키는 DB에).
# 하는 일은 모두 javaboard의 create-admin.sh에 있습니다(javaboard INSTALL.md 6). javaboard가 ../javaboard가 아니면
# 환경변수 JAVABOARD_DIR로 알려 줍니다.
set -eu
cd "$(dirname "$0")"
core=${JAVABOARD_DIR:-../javaboard}
if [ ! -x "$core/create-admin.sh" ]; then
    echo "$core/create-admin.sh가 없습니다. javaboard를 옆 폴더에 받거나(git pull) JAVABOARD_DIR로 위치를 알려 주세요." >&2
    exit 1
fi
JAVABOARD_SITE_DIR=$(pwd) exec "$core/create-admin.sh" "$@"
