# StreamCore MetadataCompanion

Independent add-on; preserve package nl.streamcore.metadata.tmdb and generic IPC compatibility. No changes to Core during migration prior to a successful APK and physical UAT. Maintain tests, synthetic network fixtures, lint, source/history secret scan, artifact scan, runtime inventory and Core integration gate. No real API credentials in code, logs, artifacts or CI. Owner confirmed provider rights and authorized public distribution on 2026-12-22. APKs must pass security gates before upload; official releases require explicit release authorization and documented UAT status. No weakening repository security. Use feature branches and PRs after bootstrap; auto-merge owner-authorized and scope-reviewed PRs only after all mandatory checks; no publication without explicit release authorization. VersionCode must increase for upgrades; independent SemVer. Signing only on reviewed release branch with independent environment-scoped key and certificate pin. Stop on mismatched APK package/version/signer/commit. Retain prior signed releases for upgrade testing.

Branch names (confirmed by the owner, 30 December 2026, the same in all four repositories): `feature/vX.Y.Z-topic`, `fix/vX.Y.Z-topic`, `chore/topic`, `release/vX.Y.Z`. Never push work on an automatically assigned name such as `claude/...`; see [branching](docs/branches.md).

Updates of building blocks (owner decision, 30 December 2026): Dependabot for security leaks only, ordinary updates by hand once per version on one `chore/vX.Y.Z-updates` branch. See [updates and forks](docs/branches.md#updates-of-building-blocks--owner-decision-30-december-2026).

## Product direction (22 December 2026)

StreamCore is a feature-rich IPTV Media Library, not a self-hosted server or media downloader. The Companion enriches authorized streaming catalogs with optional metadata, automation and conservative API usage, preserving generic local-first Core and F-Droid AntiFeatures separation. No ads, tracking or paid feature gates. Future cross-device knowledge and API coordination is roadmap only; do not imply it is implemented. Keep provider credentials and terms isolated and optional.

## Separation of Core and add-ons — design principle, owner decision 25 December 2026

- Core knows no external content or metadata service and no address of one. Everything specific to a service lives here.
- Consent for a service is asked, stored and enforced here, off by default, and offered during onboarding. Pass nothing to Core about a service that is off, not even that it exists.
- Opening another app or a website is a separate choice of the user, and happens only after a tap. The link comes from fetched metadata, never from a fixed address of that service in this app. Core receives an opaque handover, never the address.
- No tracking, advertising or other AntiFeature in this app. Say before the user chooses what the external app or site does.
- Capabilities are generic, versioned and additive; `ipc/` files stay identical in both repositories.

[Full principle in Core](https://github.com/onassau/StreamCore/blob/develop/AGENTS.md#non-negotiable-architecture).

## Delivery — owner approval 23 December 2026

One branch per increment, fixes on the same branch, one GO per work package, auto-merge after mandatory exact checks. Repository auto-merge enabled and verified. Do not waive CI, branch protection, certificate pinning, upgrade or signing controls. One-action official release remains a goal; retain current protected flow until verified. Coordinate future metadata requests with [Synced Devices Mesh](https://github.com/onassau/StreamCore-SyncedDevicesMesh), using generic Core capability and no shared tokens.

Artifact naming follows Core: APK `StreamCore-MetadataCompanion-v<versionName>-b<versionCode>-debug.apk`, downloaded zip `StreamCore-MetadataCompanion-v<versionName>-b<versionCode>-debug-apk.zip`. Derive the label from the built APK with `tools/apk-version.py --build-label`; never use an unversioned download name.

## Demo data — owner decision, 25 December 2026

`Demo-data/` holds fictional metadata, artwork and a Big Buck Bunny trailer (CC BY 3.0) that ship in the APK. Demo identifiers have ten digits and start with `99`; demo titles, the demo token and demo pictures never leave the device. Demo mode is off by default, survives a restart, and answers through the normal client. Extend `metadata.json` with a title that shows each new feature. `tools/render` runs the real Core with this companion and takes the screenshots; it is not part of either APK.

## Documentation standard — owner decision, 26 December 2026

The README on `develop` is the standard for all three apps, at all times:

- Every section: one product panel with real screens, a few plain sentences, and one drawing that explains the idea ("before → after" or three steps, few words, readable on a phone).
- Panels come from `tools/showcase.mjs`, drawings from `tools/explain.py`. Update them when the screen or the behavior changes. Only fictional titles, sources and devices.
- Versions, build numbers and badges come from `docs/versions.json`. StreamCore lists the release and the development version of every app; an add-on lists its own two and only the last signed release of the other apps (owner decision, 27 December 2026). So a new development version is edited in the app itself and in StreamCore, and a signed release in all three repositories. Run `python3 tools/docs-check.py --write` after it. CI fails when a version, badge, link or drawing is missing.
- Which versions work together stands in one place: [the compatibility overview](https://github.com/onassau/StreamCore/blob/develop/docs/compatibility.md) in StreamCore, which defines the IPC contracts (owner decision, 27 December 2026). After a meaningful change, in any app, update it by pull request in StreamCore: a contract or capability, a minimum version, a release or a new add-on. Name build number ranges, and say what was not established. Not every add-on relates to the others or needs an equal version number.
- `main` shows the same README after a release. Never claim a physical test that was not done.
