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
onassau/streamcore/.github/workflows/ecosystem-gate.yml@d49b4e7b90a48d6f1682de9518558941c02d7453,
reactivecircus/android-emulator-runner@a421e43855164a8197daf9d8d40fe71c6996bb0d
```
<!-- actions-allowlist:end -->

The same commits must be allowed under Settings → Actions → General. Add new ones there before a pull request that uses them: until then its workflows end in `startup_failure` without any job or check. Such a run cannot be repeated; only a new commit starts the checks. Remove an old commit there only when neither `main` nor `develop` uses it.

## Test builds

Every repository has one key for its test builds, apart from the release key. Android CI signs the debug APK with it, so a newer test build installs over an older one and keeps its data.

- The key is the repository secret `TEST_SIGNING_KEYSTORE_B64`. Its certificate is pinned in `tools/test-signing-certificate.txt`, and another key stops the build.
- Without the secret, as in a fork or a Dependabot run, the APK has a temporary signature and the run shows a warning. Such a build does not install over another one.
- The secret is available to every workflow run on a branch of this repository. It must therefore never sign a release, and the release key never signs a test build.
- When the key is lost or leaked, make a new one, replace the secret and the certificate, and remove the installed test app once.
