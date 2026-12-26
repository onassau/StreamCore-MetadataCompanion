<img src="docs/images/showcase/addon.webp" alt="Works alone, shines together. The same film in StreamCore without and with the Metadata Companion." width="100%">

# StreamCore — Metadata Companion

[![Android CI (develop)](https://github.com/onassau/StreamCore-MetadataCompanion/actions/workflows/android.yml/badge.svg?branch=develop)](https://github.com/onassau/StreamCore-MetadataCompanion/actions/workflows/android.yml)
[![Companion integration (develop)](https://github.com/onassau/StreamCore-MetadataCompanion/actions/workflows/companion-integration.yml/badge.svg?branch=develop)](https://github.com/onassau/StreamCore-MetadataCompanion/actions/workflows/companion-integration.yml)
[![Signed release workflow](https://github.com/onassau/StreamCore-MetadataCompanion/actions/workflows/release.yml/badge.svg?branch=release%2Fv0.1.7-alpha)](https://github.com/onassau/StreamCore-MetadataCompanion/releases/tag/v0.1.7-alpha)

**Richer IPTV, without the noise.**

**IPTV, the way it should be. Powerful. No ads. No nonsense.**

Your provider sends a file name. This add-on brings the film: artwork, ratings, cast, the story, the rest of the series and the trailer. You decide what it may look up, and StreamCore works without it too.

[**Try the demo**](#try-it-without-a-token) · [How the apps work together: architecture](https://github.com/onassau/StreamCore/blob/develop/docs/architecture.md) · [StreamCore](https://github.com/onassau/StreamCore)

| | |
| --- | --- |
| **From file name to film** | Posters, backdrops, plot, genres, ratings, cast, crew and related titles |
| **The whole series** | Films by year or by the timeline of the story, seasons with release dates |
| **Trailers** | Played inside StreamCore; every source is off until you turn it on |
| **Careful with your data** | Never receives stream addresses, passwords or viewing history |

This optional Android add-on connects [StreamCore](https://github.com/onassau/StreamCore) to TMDB using your own API token. It is an optional independently installed service integration for the IPTV Media Library, not an IPTV provider, downloader or self-hosted media server. StreamCore remains usable without it. The modular architecture is designed around local-first operation and F-Droid AntiFeatures separation; no F-Droid approval or classification is claimed.

> **You are reading the development documentation (v0.7.0-alpha).** Lists and trailers are not in the signed download yet and still need testing on a physical phone. For the released app, see the [main branch](https://github.com/onassau/StreamCore-MetadataCompanion/blob/main/README.md).

[**Try the development version v0.7.0-alpha (build 20)**](https://github.com/onassau/StreamCore-MetadataCompanion/actions/workflows/android.yml?query=branch%3Adevelop+is%3Asuccess) · [Signed APK v0.1.7-alpha (build 11)](https://github.com/onassau/StreamCore-MetadataCompanion/releases/tag/v0.1.7-alpha) · [Release history](https://github.com/onassau/StreamCore-MetadataCompanion/releases) · [Release notes](docs/releases/v0.1.7-alpha.md)

Android 10 or later. First official signed alpha released 22 December 2026. The development version is meant for StreamCore v0.8.0; film series need at least v0.7.8; season schedules need v0.7.1, lists v0.7.0 and trailers at least v0.6.15. The released version is tested against [Core v0.6.7 build 86](https://github.com/onassau/StreamCore/releases/tag/v0.6.7), now officially signed and published. Compatibility with older Core versions is not guaranteed.

## Try it without a token

The Companion contains its own [demo data](Demo-data/README.md): 49 films and 15 series with ratings, cast, film series, lists and a trailer. All of it is fictional and nothing goes over the internet.

1. Install both development versions.
2. Open StreamCore and choose **Laat me de app zien**. The tour uses the demo provider.
3. Pair the Companion on the add-ons page. Its demo is switched on already.

StreamCore then has streams from one app and knowledge from the other, connected exactly as with real data. With your own token as well, demo titles stay on your device and all others are looked up as usual. The demo starts in v0.6.0-alpha and is not yet tested on a physical phone. [How the demo provider works](https://github.com/onassau/StreamCore/blob/develop/docs/demo-provider.md)

<img src="docs/images/showcase/order.webp" alt="The whole story in the right order. A film series by release and by the timeline of the story." width="100%">

## Versions

| App | Signed release | Development version | Test build |
| --- | --- | --- | --- |
| [StreamCore](https://github.com/onassau/StreamCore/tree/develop) | [v0.6.7 (build 86)](https://github.com/onassau/StreamCore/releases/tag/v0.6.7) | **v0.8.0 (build 112)** | [latest from develop](https://github.com/onassau/StreamCore/actions/workflows/android.yml?query=branch%3Adevelop+is%3Asuccess) |
| [Metadata Companion](https://github.com/onassau/StreamCore-MetadataCompanion/tree/develop) | [v0.1.7-alpha (build 11)](https://github.com/onassau/StreamCore-MetadataCompanion/releases/tag/v0.1.7-alpha) | **v0.7.0-alpha (build 20)** | [latest from develop](https://github.com/onassau/StreamCore-MetadataCompanion/actions/workflows/android.yml?query=branch%3Adevelop+is%3Asuccess) |
| [Synced Devices Mesh](https://github.com/onassau/StreamCore-SyncedDevicesMesh/tree/develop) | none yet | **v0.8.0-alpha (build 20)** | [latest from develop](https://github.com/onassau/StreamCore-SyncedDevicesMesh/actions/workflows/android.yml?query=branch%3Adevelop+is%3Asuccess) |

A test build is a debug build, not a release. Open the newest successful run and download the APK under **Artifacts**; this needs a GitHub login. Every test build has its own temporary signature, so Android will not install it over the release or over another test build. Removing the installed app also deletes its local data.

## How it works

![StreamCore asks, the Companion looks it up, your catalog stays private](docs/diagrams/overview.svg)

<table><tr>
<td align="center"><img src="docs/images/welcome.webp" alt="Welcome step that explains the companion" width="200"><br><sub>Guided start</sub></td>
<td align="center"><img src="docs/images/metadata.webp" alt="Step for your own API token and attribution" width="200"><br><sub>Your own token</sub></td>
<td align="center"><img src="docs/images/trailers.webp" alt="Step with optional trailer sources" width="200"><br><sub>Trailer sources</sub></td>
<td align="center"><img src="docs/images/dashboard.webp" alt="Dashboard with readiness and settings" width="200"><br><sub>Dashboard</sub></td>
</tr></table>

Real app screens from the development version, v0.1.8-alpha, in English. The app also has Dutch and a light theme.

## What does it do?

- Add posters, backdrops, plot descriptions, genres, ratings, runtime, original language, cast and crew, and related titles where available.
- Find a movie or series by title in Core, review candidates and remember a confirmed match. A paired compatible Core can request metadata automatically if enabled; manual review is still available.
- **Set up with StreamCore (v0.7.0-alpha):** one short page during the first start of StreamCore covers identity, metadata and trailers. Every source stays off until you switch it on, one by one or all together.
- Dutch or English, following StreamCore or your own choice under **Voorkeuren**.
- Requests start at 300 ms apart and at most 240 a minute; a refusal by the service slows them down at once.
- Guided onboarding walks through your own token, attribution, optional trailer source preferences, secure pairing and readiness.
- An expandable Material 3 dashboard shows configuration and readiness; choose system, light or dark theme, Dutch or English.
- Adaptive API pacing starts conservatively, adjusts within limits and respects actual rate-limit responses and Retry-After. A manual interval is available. The add-on does not promise unlimited requests.
- Lists (in development, v0.2.0-alpha): browse popular, new, upcoming and top rated titles, filter by genre, period and streaming service, open film series, and add public lists by address or number. StreamCore turns them into categories and compares them with your catalog on the device. The Companion only receives the search or list, never your catalog. [Design and privacy](https://github.com/onassau/StreamCore/blob/develop/docs/external-discovery-collections.md).
- Film series (in development, v0.5.0-alpha): the films of a series by year of release or by the timeline of the story, for 79 well-known series. All other TMDB collections work by year. [Where the order comes from](docs/film-series.md). Since v0.6.1-alpha the list of timelines updates itself from this repository, without an app update; one switch turns that off.
- Season schedules (in development, v0.3.0-alpha): seasons, episodes and release dates of one series, so StreamCore can show what is missing and what is coming. More list filters: score, length and spoken language.
- Trailers (in development, v0.1.8-alpha): Digital Digest and Internet Archive, each off by default. They are searched on the device in a downloaded list, StreamCore plays through a temporary stream, and an optional SOCKS proxy such as Tor hides your IP address.
- YouTube trailers (in development, v0.5.0-alpha) open outside StreamCore, in the YouTube app or your browser, only if you choose that here. Off by default, and then StreamCore does not show them. This app contains no YouTube address and never contacts YouTube; the way a link is written comes from Wikidata. YouTube's own terms, ads and tracking apply after opening. [Privacy, IPC, coverage and what is not proven](https://github.com/onassau/StreamCore/blob/develop/docs/companion-trailers.md).

## Roadmap — planned, not shipped

Trailers are integrated in development and wait for physical testing. After that: richer metadata and discovery. Synced Devices Mesh and Distributed Stream Intelligence aim to reuse validated metadata and technical stream observations across explicitly paired devices, avoiding redundant API calls and honoring per-account rate limits and consent. The Companion is designed to evolve within that generic capability boundary; cross-device orchestration is not implemented. [Core roadmap](https://github.com/onassau/StreamCore/blob/develop/docs/project-plan.md).

## Get started

1. Choose the development version or the released version above and install the APK. Install a compatible Core APK separately. Keep the two apps' signing keys independent.
2. Open **StreamCore – Metadata Companion** from your launcher. Follow onboarding and create your own API Read Access Token in [TMDB account API settings](https://www.themoviedb.org/settings/api). Review [API documentation](https://developer.themoviedb.org/docs/getting-started) and [attribution requirements](https://developer.themoviedb.org/docs/faq).
3. Import an approved official logo as PNG from [TMDB logos and attribution](https://www.themoviedb.org/about/logos-attribution), preserving its colors and aspect ratio (max 512 KiB). It stays on your device. Confirm that your intended use, caching and host transfer/display comply with applicable terms; otherwise leave live lookup disabled.
4. Enter the token in the Companion's secure dialog. Never share it in chat, logs, screenshots or repository settings.
5. In StreamCore, open Settings → Add-ons → Metadata (v0.6.7: Metadata-instellingen) or a movie/series detail, select the Companion and pair. Trailers are paired separately under Add-ons → Trailers. Confirm the calling package and signer displayed by Companion. Return to Core and search or enable optional automatic metadata.
6. Review a proposed match when necessary. Your metadata is stored locally by Core. You can revoke pairing or delete the token in Companion; cached metadata can be removed separately in Core.

If Android rejects an upgrade because a debug installation uses a different signer, do not remove an existing app unless you understand the consequences: uninstalling deletes its local settings. Never replace a signing key to force an upgrade.

## Privacy and network

The Companion holds your API token locally using AES-256-GCM and Android Keystore. It sends metadata search fields (title/type/year/language) and selected external IDs to the service, not IPTV addresses, credentials or watch history. Poster and backdrop requests are bounded and use the designated HTTPS CDN. Provider requests obey the Companion's rolling request guard and upstream cooldown; Core decides when and whether optional enrichment runs. There is no live API token in CI and no telemetry implemented by this add-on. The service itself is external and has its own terms and privacy practices. With *Film series → Update timelines over the internet* on (the default), the app also fetches one public text file from GitHub, at most once a day. Nothing is sent along; GitHub sees your IP address.

## Release verification

The first official signed alpha passed the protected signing workflow, certificate pin verification, checksum checks, fresh-install smoke test and publication. There was no prior official signed Companion APK to exercise an upgrade; a repeated physical UAT of build 11 was explicitly waived, not recorded as passed. See the [release evidence](docs/releases/v0.1.7-alpha.md). The release assets include its APK, SHA256SUMS, certificate fingerprint and source commit.

## For developers

Independent Android application (package `nl.streamcore.metadata.tmdb`, current development build v0.7.0-alpha, versionCode 20). JDK 17, Android SDK 35, Gradle 8.9:
```sh
gradle :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Synthetic tests and integration CI do not need a live token. Generic v2 IPC keeps TMDB-specific implementation outside Core. Core integration is pinned to source `b2a63d7fb534d8d2bceca129bac9c40a58b475b5`.

[Trailers: privacy and IPC](https://github.com/onassau/StreamCore/blob/develop/docs/companion-trailers.md) · [How the apps work together](https://github.com/onassau/StreamCore/blob/develop/docs/architecture.md) · [Headless IPC](docs/headless-ipc.md) · [Intelligent matching](docs/intelligent-matching.md) · [Migration and release policy](docs/migration.md) · [Maintainer guide](AGENTS.md) · [Report an issue](https://github.com/onassau/StreamCore-MetadataCompanion/issues)

## Attribution and distribution

The owner reviewed provider rights and attribution and authorized public source/APK distribution on 22 December 2026. This is the owner's documented decision, not an independent legal assessment or provider endorsement. Official TMDB branding is not bundled; use the approved locally imported logo and required notices. If separate host attribution or other rights are required and not satisfied, do not enable live lookup. F-Droid submission/classification requires a separate review.

TMDB references: [authentication](https://developer.themoviedb.org/docs/authentication-application) · [search and query details](https://developer.themoviedb.org/docs/search-and-query-for-details).
