#!/usr/bin/env bash
# Install the newest nook release from GitHub on the phone, over adb (USB or Wireless debugging).
#   nook/update.sh            newest nook/* release
#   nook/update.sh <tag>      a specific one, e.g. nook/1.12.3.0-2
# Refuses an APK not signed with the nook key, and one that isn't newer than what's installed.
# Why not Obtainium: the phone's work profile (Intune) forbids installs from unknown sources,
# adb installs are the one path left. See NOOK.md "Updating the phone".
set -euo pipefail

REPO=nookware/nook-launcher
PKG=de.nbax.nook.launcher
CERT=b0e1dd75d1b689c8f0dd8de1fa6281d765d83c2fc72dcc2267ffe29cef5da985   # nook-release.jks
SDK=${ANDROID_HOME:-$HOME/Android/Sdk}
BT=$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)

die() { echo "update: $*" >&2; exit 1; }

# --- phone: USB, or a paired phone that has Wireless debugging on (found via mDNS)
device() { adb devices | awk 'NR>1 && $2=="device"{print $1; exit}'; }
if [ -z "$(device)" ]; then
  echo "no phone attached, looking for one with Wireless debugging on…"
  for _ in 1 2 3 4 5; do
    addr=$(adb mdns services 2>/dev/null | awk '/_adb-tls-connect/{print $NF; exit}')
    [ -n "$addr" ] && { adb connect "$addr" >/dev/null; sleep 1; }
    [ -n "$(device)" ] && break
    sleep 2
  done
fi
DEV=$(device); [ -n "$DEV" ] || die "no phone. Turn on Wireless debugging (quick settings tile) or plug in USB."
A=(adb -s "$DEV")

# --- release
TAG=${1:-$(gh release list -R "$REPO" --limit 20 --json tagName,isDraft --jq '[.[]|select(.isDraft|not)|.tagName|select(startswith("nook/"))][0]')}
[ -n "$TAG" ] || die "no nook release found"
TMP=$(mktemp -d); trap 'rm -rf "$TMP"' EXIT
gh release download "$TAG" -R "$REPO" -p '*.apk' -D "$TMP" >/dev/null
APK=$(ls "$TMP"/*.apk | head -1)

# --- checks
got=$("$BT/apksigner" verify --print-certs "$APK" 2>/dev/null | awk '/certificate SHA-256 digest/{print $NF; exit}')
[ "$got" = "$CERT" ] || die "$TAG is not signed with the nook key ($got) — not installing"
badging=$("$BT/aapt2" dump badging "$APK")
pkg=$(sed -nE "s/^package: name='([^']+)'.*/\1/p" <<<"$badging")
new=$(sed -nE "s/^package: .*versionCode='([0-9]+)'.*/\1/p" <<<"$badging")
name=$(sed -nE "s/^package: .*versionName='([^']+)'.*/\1/p" <<<"$badging")
[ "$pkg" = "$PKG" ] || die "$TAG contains $pkg, expected $PKG"
cur=$("${A[@]}" shell dumpsys package "$PKG" | sed -nE 's/.*versionCode=([0-9]+).*/\1/p' | head -1)
if [ -n "$cur" ] && [ "$new" -le "$cur" ]; then
  echo "up to date: phone has $cur, $TAG is $new"; exit 0
fi

echo "installing $TAG ($name, $new) on $DEV (was ${cur:-not installed})"
"${A[@]}" install -r "$APK" | tail -1
