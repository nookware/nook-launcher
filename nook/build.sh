#!/usr/bin/env bash
# Build the nook flavor.  Usage: nook/build.sh [debug|release] [--install]
#
# Upstream's release signingConfig demands KEY_STORE_PASSWORD/KEY_ALIAS/KEY_PASSWORD
# while Gradle configures, even for debug builds. We never use that config (nook.gradle
# swaps in the nook key), so feed it dummies instead of patching upstream's build file.
set -euo pipefail
cd "$(git -C "$(dirname "$0")" rev-parse --show-toplevel)"

type=${1:-debug}
case $type in debug) T=Debug ;; release) T=Release ;; *) echo "usage: $0 [debug|release] [--install]" >&2; exit 2 ;; esac

export ANDROID_HOME=${ANDROID_HOME:-$HOME/Android/Sdk}
[ -f local.properties ] || echo "sdk.dir=$ANDROID_HOME" > local.properties

./gradlew -q ":app:assembleNook$T" \
  -PKEY_STORE_PASSWORD=unused -PKEY_ALIAS=unused -PKEY_PASSWORD=unused

apk=$(ls -t app/build/outputs/apk/nook/"$type"/*.apk | head -1)
echo "$apk"

if [ "${2:-}" = "--install" ]; then
  adb install -r "$apk"
fi
