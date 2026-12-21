#!/usr/bin/env bash
# Build Board debug APK and drop a versioned copy in dist/.
set -e
export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@17}"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
cd "$(dirname "$0")/.."
./gradlew assembleDebug
N="$(cat .buildno 2>/dev/null || echo 1)"
mkdir -p dist
cp app/build/outputs/apk/debug/app-debug.apk "dist/board-v$N.apk"
echo "$((N+1))" > .buildno
echo "Built dist/board-v$N.apk"
