# source scripts/env.sh — toolchain paths installed by setup_android_sdk.sh
export JAVA_HOME="${JDK_HOME:-$HOME/.local/jdk-21}"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"
