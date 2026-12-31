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

## Documentation standard — owner decision, 26 and 31 December 2026

The documentation of all four apps is one book. A reader starts at the README, which sells the app, and follows links to the handbook, which explains it.

**The README on `develop` is a product page** for people who are not technical. The order is the same in every app:

1. Panel, name, one sentence, badges.
2. What the app is, in a few sentences, and its versions: name, version and build of `main` and `develop`, each with a link to the [changelog](CHANGELOG.md).
3. One section per feature: a panel with real screens, a few plain sentences, one drawing that explains the idea ("before → after" or three steps, few words, readable on a phone), a link to the page of the handbook, and where to find it in the app.
4. A table with everything it can do, get started in three steps, the latest release notes, privacy, and the chapters of the handbook.

Not on the README: building, tests, architecture, contracts, AI, names of files or classes.

**A feature belongs to the app that brings it**, also when StreamCore shows it. Screens, panels and pages of what an add-on adds live in the repository of that add-on. StreamCore names each add-on briefly and links to it.

**The handbook in `docs/` follows the writing style of Home Assistant.** [The table of contents](docs/README.md) has five chapters in every app: getting started, everything you can do, settings and help, how it works, building along.

- A page that explains how to do something: what you need before you begin, numbered steps, "You are done when…", limits, related pages. Troubleshooting: the symptom, the cause, the solution.
- Headings in sentence case, labels of the app in **bold** and in the words of the English app, places as **Settings > X > Y**.
- `guide/` for getting started and help, `features/` for one page per feature, `technical/` for how it works, `development/` for building, `history/` for the archive. Every page can be reached from the README. An old design goes to the archive with a note on top; content does not disappear.
- Never overwrite newer documentation without a reason; add to it.

**What stays the same**

- Panels come from `tools/showcase.mjs`, drawings from `tools/explain.py`. Update them when the screen or the behavior changes. Only fictional titles, sources and devices.
- Versions, build numbers and badges come from `docs/versions.json`. StreamCore lists the release and the development version of every app; an add-on lists its own two and only the last signed release of the other apps (owner decision, 27 December 2026). So a new development version is edited in the app itself and in StreamCore, and a signed release in all three repositories. Run `python3 tools/docs-check.py --write` after it. CI fails when a version, badge, link or drawing is missing.
- Which versions work together stands in one place: [the compatibility overview](https://github.com/onassau/StreamCore/blob/develop/docs/compatibility.md) in StreamCore, which defines the IPC contracts (owner decision, 27 December 2026). After a meaningful change, in any app, update it by pull request in StreamCore: a contract or capability, a minimum version, a release or a new add-on. Name build number ranges, and say what was not established. Not every add-on relates to the others or needs an equal version number.
- `main` shows the same README after a release. Never claim a physical test that was not done.
