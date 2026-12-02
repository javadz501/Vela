#!/bin/bash
# Stage ABI-specific APKs when splits are enabled; otherwise stage the single non-split APK.
#   stage-apks.sh <prefix> <single-name>
# Split builds produce only <prefix>-armv7, -arm64, -x86, and -x86_64 APKs.
# Non-split builds retain the single-name behavior used by ordinary main/canary builds.
set -euo pipefail
prefix="$1"; single="$2"
out=app/build/outputs/apk/release
if [ -f "$out/app-armeabi-v7a-release.apk" ]; then
  for abi in armeabi-v7a arm64-v8a x86 x86_64; do
    test -s "$out/app-$abi-release.apk"
  done
  cp "$out/app-armeabi-v7a-release.apk" "$prefix-armv7.apk"; echo "$prefix-armv7.apk"
  cp "$out/app-arm64-v8a-release.apk" "$prefix-arm64.apk"; echo "$prefix-arm64.apk"
  cp "$out/app-x86-release.apk" "$prefix-x86.apk"; echo "$prefix-x86.apk"
  cp "$out/app-x86_64-release.apk" "$prefix-x86_64.apk"; echo "$prefix-x86_64.apk"
else
  test -s "$out/app-release.apk"
  cp "$out/app-release.apk" "$single"; echo "$single"
fi
