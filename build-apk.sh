#!/usr/bin/env sh
set -e
DIR=$(cd "$(dirname "$0")" && pwd)
export ANDROID_HOME="D:/Android/Sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
cd "$DIR"
./gradlew assembleDebug --no-daemon
echo "APK: $DIR/app/build/outputs/apk/debug/app-debug.apk"
