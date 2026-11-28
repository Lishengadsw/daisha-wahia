#!/usr/bin/env sh
set -e
DIR=$(cd "$(dirname "$0")" && pwd)
ADB="D:/Android/Sdk/platform-tools/adb.exe"
# 无线调试时可先： "$ADB" connect <手机IP>:5555
"$ADB" install -r "$DIR/app/build/outputs/apk/debug/app-debug.apk"
