# StreamCore — Metadata Companion

[![Android CI (develop)](https://github.com/onassau/StreamCore-MetadataCompanion/actions/workflows/android.yml/badge.svg?branch=develop)](https://github.com/onassau/StreamCore-MetadataCompanion/actions/workflows/android.yml)
[![Companion integration (develop)](https://github.com/onassau/StreamCore-MetadataCompanion/actions/workflows/companion-integration.yml/badge.svg?branch=develop)](https://github.com/onassau/StreamCore-MetadataCompanion/actions/workflows/companion-integration.yml)
[![Signed release workflow](https://github.com/onassau/StreamCore-MetadataCompanion/actions/workflows/release.yml/badge.svg?branch=release%2Fv0.1.7-alpha)](https://github.com/onassau/StreamCore-MetadataCompanion/releases/tag/v0.1.7-alpha)

**Richer IPTV, without the noise.**

**IPTV, the way it should be. Powerful. No ads. No nonsense.**

Turn a basic IPTV catalog into a rich viewing experience: film and series artwork, ratings, cast, descriptions and related titles. Optional automation brings that information into StreamCore while keeping you in control of matching, API usage and the integration itself.

This optional Android add-on connects [StreamCore](https://github.com/onassau/StreamCore) to TMDB using your own API token. It is an optional independently installed service integration for the IPTV Media Library, not an IPTV provider, downloader or self-hosted media server. StreamCore remains usable without it. The modular architecture is designed around local-first operation and F-Droid AntiFeatures separation; no F-Droid approval or classification is claimed.

[**Download the signed APK — v0.1.7-alpha (build 11)**](https://github.com/onassau/StreamCore-MetadataCompanion/releases/tag/v0.1.7-alpha) · [Release history](https://github.com/onassau/StreamCore-MetadataCompanion/releases) · [Release notes](docs/releases/v0.1.7-alpha.md)

Android 10 or later. First official signed alpha released 22 December 2026. Integration is tested against [Core v0.6.7 build 86](https://github.com/onassau/StreamCore/releases/tag/v0.6.7), now officially signed and published. Compatibility with older Core versions is not guaranteed.

## Versions

| App | Signed release | Development version | Test build |
| --- | --- | --- | --- |
| [StreamCore](https://github.com/onassau/StreamCore/tree/develop) | [v0.6.7 (build 86)](https://github.com/onassau/StreamCore/releases/tag/v0.6.7) | **v0.6.17 (build 97)** | [latest from develop](https://github.com/onassau/StreamCore/actions/workflows/android.yml?query=branch%3Adevelop+is%3Asuccess) |
| [Metadata Companion](https://github.com/onassau/StreamCore-MetadataCompanion/tree/develop) | [v0.1.7-alpha (build 11)](https://github.com/onassau/StreamCore-MetadataCompanion/releases/tag/v0.1.7-alpha) | **v0.1.8-alpha (build 12)** | [latest from develop](https://github.com/onassau/StreamCore-MetadataCompanion/actions/workflows/android.yml?query=branch%3Adevelop+is%3Asuccess) |
| [Synced Devices Mesh](https://github.com/onassau/StreamCore-SyncedDevicesMesh/tree/develop) | none yet | **v0.5.0-alpha (build 17)** | [latest from develop](https://github.com/onassau/StreamCore-SyncedDevicesMesh/actions/workflows/android.yml?query=branch%3Adevelop+is%3Asuccess) |

A test build is a debug build, not a release. Open the newest successful run and download the APK under **Artifacts**; this needs a GitHub login. Every test build has its own temporary signature, so Android will not install it over the release or over another test build. Removing the installed app also deletes its local data.

## How it works

![StreamCore asks, the Companion looks it up, your catalog stays private](docs/diagrams/overview.svg)

<table><tr>
<td align="center"><img src="docs/images/welcome.webp" alt="Welcome step that explains the companion" width="200"><br><sub>Guided start</sub></td>
<td align="center"><img src="docs/images/metadata.webp" alt="Step for your own API token and attribution" width="200"><br><sub>Your own token</sub></td>
<td align="center"><img src="docs/images/trailers.webp" alt="Step with optional trailer sources" width="200"><br><sub>Prepared, not available yet</sub></td>
<td align="center"><img src="docs/images/dashboard.webp" alt="Dashboard with readiness and settings" width="200"><br><sub>Dashboard</sub></td>
</tr></table>

Real app screens from v0.1.7-alpha, in English. The app also has Dutch and a light theme. Curious what is coming? See the [development version v0.1.8-alpha](https://github.com/onassau/StreamCore-MetadataCompanion/blob/develop/README.md) with online trailers. It is not in this download.

## What does it do?

- Add posters, backdrops, plot descriptions, genres, ratings, runtime, original language, cast and crew, and related titles where available.
- Find a movie or series by title in Core, review candidates and remember a confirmed match. A paired compatible Core can request metadata automatically if enabled; manual review is still available.
- Guided onboarding walks through your own token, attribution, optional trailer source preferences, secure pairing and readiness.
- An expandable Material 3 dashboard shows configuration and readiness; choose system, light or dark theme, Dutch or English.
- Adaptive API pacing starts conservatively, adjusts within limits and respects actual rate-limit responses and Retry-After. A manual interval is available. The add-on does not promise unlimited requests.
- Trailer source preferences prepare future support. Live trailer discovery and online playback are not yet available.

## Roadmap — planned, not shipped

StreamCore's upcoming discovery and trailer experience may use optional provider capabilities. Synced Device Knowledge and Distributed Stream Intelligence aim to reuse validated metadata and technical stream observations across explicitly paired devices, avoiding redundant API calls and honoring per-account rate limits and consent. The Companion is designed to evolve within that generic capability boundary; cross-device orchestration and online trailer discovery are not implemented in this release. [Core roadmap](https://github.com/onassau/StreamCore/blob/develop/docs/project-plan.md).

## Get started

1. Download the signed APK under **Assets** on the release page and install it. Install a compatible Core APK separately. Keep the two apps' signing keys independent.
2. Open **StreamCore – Metadata Companion** from your launcher. Follow onboarding and create your own API Read Access Token in [TMDB account API settings](https://www.themoviedb.org/settings/api). Review [API documentation](https://developer.themoviedb.org/docs/getting-started) and [attribution requirements](https://developer.themoviedb.org/docs/faq).
3. Import an approved official logo as PNG from [TMDB logos and attribution](https://www.themoviedb.org/about/logos-attribution), preserving its colors and aspect ratio (max 512 KiB). It stays on your device. Confirm that your intended use, caching and host transfer/display comply with applicable terms; otherwise leave live lookup disabled.
4. Enter the token in the Companion's secure dialog. Never share it in chat, logs, screenshots or repository settings.
5. In Core's metadata/add-on settings or a movie/series detail, select the Companion and pair. Confirm the calling package and signer displayed by Companion. Return to Core and search or enable optional automatic metadata.
6. Review a proposed match when necessary. Your metadata is stored locally by Core. You can revoke pairing or delete the token in Companion; cached metadata can be removed separately in Core.

If Android rejects an upgrade because a debug installation uses a different signer, do not remove an existing app unless you understand the consequences: uninstalling deletes its local settings. Never replace a signing key to force an upgrade.

## Privacy and network

The Companion holds your API token locally using AES-256-GCM and Android Keystore. It sends metadata search fields (title/type/year/language) and selected external IDs to the service, not IPTV addresses, credentials or watch history. Poster and backdrop requests are bounded and use the designated HTTPS CDN. Provider requests obey the Companion's rolling request guard and upstream cooldown; Core decides when and whether optional enrichment runs. There is no live API token in CI and no telemetry implemented by this add-on. The service itself is external and has its own terms and privacy practices.

## Release verification

The first official signed alpha passed the protected signing workflow, certificate pin verification, checksum checks, fresh-install smoke test and publication. There was no prior official signed Companion APK to exercise an upgrade; a repeated physical UAT of build 11 was explicitly waived, not recorded as passed. See the [release evidence](docs/releases/v0.1.7-alpha.md). The release assets include its APK, SHA256SUMS, certificate fingerprint and source commit.

## For developers

Independent Android application (package `nl.streamcore.metadata.tmdb`, versionCode 11). JDK 17, Android SDK 35, Gradle 8.9:
```sh
gradle :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Synthetic tests and integration CI do not need a live token. Generic v2 IPC keeps TMDB-specific implementation outside Core. Core integration is pinned to source `11098bde6cdf2730ab643b8c3f1025c3e98763f9`.

[Headless IPC](docs/headless-ipc.md) · [Intelligent matching](docs/intelligent-matching.md) · [Migration and release policy](docs/migration.md) · [Maintainer guide](AGENTS.md) · [Report an issue](https://github.com/onassau/StreamCore-MetadataCompanion/issues)

## Attribution and distribution

The owner reviewed provider rights and attribution and authorized public source/APK distribution on 22 December 2026. This is the owner's documented decision, not an independent legal assessment or provider endorsement. Official TMDB branding is not bundled; use the approved locally imported logo and required notices. If separate host attribution or other rights are required and not satisfied, do not enable live lookup. F-Droid submission/classification requires a separate review.

TMDB references: [authentication](https://developer.themoviedb.org/docs/authentication-application) · [search and query details](https://developer.themoviedb.org/docs/search-and-query-for-details).
