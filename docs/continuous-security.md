# Continuous security gates

Source/history and artifact scans are fail-closed. Gitleaks engine is checksum pinned and self-tested per invocation; custom credential-URL, provider path and private-network checks cover added lines across Git history. Do not blanket-exempt test files. All APK, report, checksum and signed candidate uploads are scanned first. Signing uses environment-only secrets, pinned certificate and a separately digest-pinned scanner after secret cleanup. Audit scans completed log attempts incrementally with no inherited Core baseline. Owner confirmed provider rights and public distribution authorization on 2026-12-22; official releases still require successful UAT.

## Exact Actions allowlist

<!-- actions-allowlist:start -->
```
actions/checkout@3d3c42e5aac5ba805825da76410c181273ba90b1,
actions/download-artifact@9000827ccba6bdab643e8b6fd33ac0654aef8333,
actions/setup-java@d1374f8ac74474200d16ef8ecee22c7ae7a51880,
actions/upload-artifact@ea165f8d65b6e75b540449e92b4886f43607fa02,
gradle/actions/setup-gradle@ed408507eac070d1f99cc633dbcf757c94c7933a,
reactivecircus/android-emulator-runner@a421e43855164a8197daf9d8d40fe71c6996bb0d
```
<!-- actions-allowlist:end -->

The same commits must be allowed under Settings → Actions → General. Add new ones there before a pull request that uses them: until then its workflows end in `startup_failure` without any job or check. Such a run cannot be repeated; only a new commit starts the checks. Remove an old commit there only when neither `main` nor `develop` uses it.
