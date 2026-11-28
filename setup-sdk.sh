#!/usr/bin/env sh
set -e
ZIP="/d/Android/commandlinetools.zip"
SDK="/d/Android/Sdk"
mkdir -p "$SDK/cmdline-tools"
if [ ! -d "$SDK/cmdline-tools/latest/bin" ]; then
  rm -rf /tmp/android-cmdline-tools
  mkdir -p /tmp/android-cmdline-tools
  unzip -q "$ZIP" -d /tmp/android-cmdline-tools
  rm -rf "$SDK/cmdline-tools/latest"
  mv /tmp/android-cmdline-tools/cmdline-tools "$SDK/cmdline-tools/latest"
fi
export ANDROID_HOME="D:/Android/Sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
yes | "$SDK/cmdline-tools/latest/bin/sdkmanager.bat" --licenses >/dev/null 2>&1 || true
"$SDK/cmdline-tools/latest/bin/sdkmanager.bat" "platform-tools" "platforms;android-35" "build-tools;35.0.0"
