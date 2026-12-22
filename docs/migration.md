# Independent Companion migration

Source: onassau/StreamCore commit bc0741c79c21014982082cb822570af0ca576692, from feature/v067-trailer-intelligence. App version 0.1.5-alpha (versionCode 6), original package and IPC unchanged. Core removal is explicitly deferred to successful private APK and owner UAT. This repository starts from a clean source snapshot, not the whole monorepo or historical secrets.

## Release gates

Android CI (source and history scan, unit tests, lint, release APK build, manifest verification, dependency SBOM and POM license inventory, artifact scan); Companion integration (pinned Core source, IPC parity, emulator integration). Signed release requires same-commit push runs on a reviewed release branch, an independent PKCS12 key (alias companion-release), pinned signer SHA-256, post-sign verification, install/upgrade test and explicit manual dispatch. Owner confirmed provider rights and authorized public source and APK distribution on 2026-12-22; source and artifact security gates remain mandatory. Do not use the Core key. The first signed release cannot test an earlier release if none exists; physical paired UAT remains mandatory.

Environment: companion-signing; exact reviewed release branch only; secrets COMPANION_SIGNING_KEYSTORE_B64 and COMPANION_SIGNING_KEYSTORE_PASSWORD, variable COMPANION_CERT_SHA256. Never paste secrets into chat. No live TMDB token in CI. The source code may be reviewed independently of provider rights; publication of official APK releases remains gated on security checks and UAT.
