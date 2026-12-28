#!/usr/bin/env bash
set -euo pipefail
# Fresh disposable emulator; no user credentials or real provider data.
adb shell rm -rf /sdcard/Download/streamcore-ux
gradle --no-daemon :app:connectedDebugAndroidTest
mkdir -p ux-evidence
for name in 01-welcome 02-metadata 03-trailers 04-pair 05-summary 06-dashboard; do
  adb pull "/sdcard/Download/streamcore-ux/$name.png" "ux-evidence/$name.png"
done
# Reject empty files, shell error text, invalid or tiny screenshots.
python3 - <<'PY'
import pathlib, struct, hashlib
files = sorted(pathlib.Path("ux-evidence").glob("*.png"))
assert len(files) == 6, "expected six screenshots"
digests = set()
for path in files:
    data = path.read_bytes()
    assert data.startswith(b"\x89PNG\r\n\x1a\n") and data[12:16] == b"IHDR", path.name
    width, height = struct.unpack(">II", data[16:24])
    assert width >= 240 and height >= 400 and len(data) >= 1000, path.name
    digest = hashlib.sha256(data).digest()
    assert digest not in digests, "duplicate screenshot: " + path.name
    digests.add(digest)
PY
adb shell rm -rf /sdcard/Download/streamcore-ux
# Gradle may uninstall the test app. Reset only if it is still installed.
if adb shell pm path nl.streamcore.metadata.tmdb.uat | grep -q '^package:'; then
  adb shell pm clear nl.streamcore.metadata.tmdb.uat | grep -q Success
fi
