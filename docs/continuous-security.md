# Continuous security gates

Source/history and artifact scans are fail-closed. Gitleaks engine is checksum pinned and self-tested per invocation; custom credential-URL, provider path and private-network checks cover added lines across Git history. Do not blanket-exempt test files. All APK, report, checksum and signed candidate uploads are scanned first. Signing uses environment-only secrets, pinned certificate and a separately digest-pinned scanner after secret cleanup. Audit scans completed log attempts incrementally with no inherited Core baseline. Owner confirmed provider rights and public distribution authorization on 2026-12-22; official releases still require successful UAT.

## Exact Actions allowlist

<!-- actions-allowlist:start -->
```
actions/checkout@11d5960a326750d5838078e36cf38b85af677262,
actions/download-artifact@d3f86a106a0bac45b974a628896c90dbdf5c8093,
actions/setup-java@cf277c60eb25467037889841efdb72551f06f6c3,
actions/upload-artifact@ea165f8d65b6e75b540449e92b4886f43607fa02,
gradle/actions/setup-gradle@ed408507eac070d1f99cc633dbcf757c94c7933a,
reactivecircus/android-emulator-runner@a421e43855164a8197daf9d8d40fe71c6996bb0d
```
<!-- actions-allowlist:end -->
