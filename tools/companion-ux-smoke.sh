#!/usr/bin/env bash
set -euo pipefail
gradle --no-daemon :app:connectedDebugAndroidTest
mkdir -p ux-evidence
for name in 01-welcome 02-metadata 03-trailers 04-pair 05-summary 06-dashboard; do
  adb exec-out run-as nl.streamcore.metadata.tmdb cat "files/ux-evidence/$name.png" > "ux-evidence/$name.png"
  test -s "ux-evidence/$name.png"
done
# Isolate the existing Core integration fixtures from the synthetic onboarding run.
adb shell pm clear nl.streamcore.metadata.tmdb
