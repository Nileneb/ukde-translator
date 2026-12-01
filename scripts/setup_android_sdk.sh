#!/usr/bin/env bash
# Installs Android cmdline-tools, platform 35, build-tools, NDK and CMake into $ANDROID_HOME.
set -euo pipefail

ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
CMDLINE_ZIP="commandlinetools-linux-13114758_latest.zip"
NDK_VERSION="27.2.12479018"

JDK_HOME="${JDK_HOME:-$HOME/.local/jdk-21}"
# WHY: the distro ships only a JRE (no javac); Gradle/AGP need a full JDK.
if [ ! -x "$JDK_HOME/bin/javac" ]; then
  mkdir -p "$JDK_HOME"
  curl -sSfL "https://api.adoptium.net/v3/binary/latest/21/ga/linux/x64/jdk/hotspot/normal/eclipse" \
    | tar xz -C "$JDK_HOME" --strip-components=1
fi
export JAVA_HOME="$JDK_HOME"

mkdir -p "$ANDROID_HOME/cmdline-tools"
if [ ! -x "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" ]; then
  tmp="$(mktemp -d)"
  curl -sSfL -o "$tmp/tools.zip" "https://dl.google.com/android/repository/$CMDLINE_ZIP"
  unzip -q "$tmp/tools.zip" -d "$tmp"
  mv "$tmp/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"
  rm -rf "$tmp"
fi

sdk="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
# WHY: yes(1) dies of SIGPIPE once sdkmanager stops reading, which pipefail would treat as failure.
(set +o pipefail; yes | "$sdk" --licenses >/dev/null)
"$sdk" "platform-tools" "platforms;android-37.1" "build-tools;37.0.0" "ndk;$NDK_VERSION" "cmake;3.31.6"

echo "sdk.dir=$ANDROID_HOME" > "$(dirname "$0")/../android/local.properties"
echo "ANDROID_HOME=$ANDROID_HOME  NDK=$ANDROID_HOME/ndk/$NDK_VERSION  JAVA_HOME=$JDK_HOME"
