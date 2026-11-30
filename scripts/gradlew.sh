#!/usr/bin/env bash
# WSL から Windows 側の Gradle（Android Studio 付属の JDK）でビルドする。
# 例: scripts/gradlew.sh :app:testDebugUnitTest :app:assembleDebug
set -euo pipefail
cd "$(dirname "$0")/.."
win_dir=$(wslpath -w "$(pwd -P)")
exec cmd.exe /c "set JAVA_HOME=%ProgramFiles%\\Android\\Android Studio\\jbr&& cd /d ${win_dir} && gradlew.bat $*"
