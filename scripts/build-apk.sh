#!/usr/bin/env bash
# Builds build/apk/Rezo.apk, the file people install on their phones.
#
#   scripts/build-apk.sh                        version 0.1.0, build number 1
#   VERSION=1.2.0 BUILD=7 scripts/build-apk.sh  or set them (the release workflow does)
#
# Signing: with REZO_KEYSTORE (and its passwords, see app/build.gradle.kts) set, it's signed with
# the release key, so phones with an earlier release can update to it. Without it, it's signed with
# this computer's debug key: fine for your own phone, but it can't update a copy from Releases.
# The release workflow sets REZO_REQUIRE_RELEASE_KEY=1, so a missing key stops the build instead.
set -euo pipefail
cd "$(dirname "$0")/.."

if [[ -n "${REZO_REQUIRE_RELEASE_KEY:-}" && -z "${REZO_KEYSTORE:-}" ]]; then
  echo "REZO_KEYSTORE isn't set, so this can't be signed with the release key." >&2
  exit 1
fi

args=()
if [[ -n "${VERSION:-}" ]]; then args+=("-PversionName=$VERSION"); fi
if [[ -n "${BUILD:-}" ]]; then args+=("-PversionCode=$BUILD"); fi

# ${args[@]+...} so an empty list works with set -u on macOS's older bash.
./gradlew --quiet :app:assembleRelease ${args[@]+"${args[@]}"}

out=build/apk
rm -rf "$out"
mkdir -p "$out"
cp app/build/outputs/apk/release/app-release.apk "$out/Rezo.apk"
echo "Built $out/Rezo.apk"
