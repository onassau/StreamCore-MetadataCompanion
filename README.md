<img src="docs/images/showcase/hero.webp" alt="From file name to film. A list with anniversaries, a film page and the dashboard of the Companion." width="100%">

# StreamCore Metadata Companion

**Your provider sends a file name. This add-on brings the film.**

[![Android CI (develop)](https://github.com/onassau/StreamCore-MetadataCompanion/actions/workflows/android.yml/badge.svg?branch=develop)](https://github.com/onassau/StreamCore-MetadataCompanion/actions/workflows/android.yml)
[![Companion integration (develop)](https://github.com/onassau/StreamCore-MetadataCompanion/actions/workflows/companion-integration.yml/badge.svg?branch=develop)](https://github.com/onassau/StreamCore-MetadataCompanion/actions/workflows/companion-integration.yml)
[![Signed release](docs/badges/release.svg)](https://github.com/onassau/StreamCore-MetadataCompanion/releases/tag/v0.8.1)
[![Development version](docs/badges/development.svg)](https://github.com/onassau/StreamCore-MetadataCompanion/tree/develop)

An optional add-on for [StreamCore](https://github.com/onassau/StreamCore), the IPTV Media Library for Android. It adds artwork, ratings, cast, stories, film series, lists and trailers. You choose what it may look up, and StreamCore works without it too.

[**Download the signed release v0.8.1**](https://github.com/onassau/StreamCore-MetadataCompanion/releases/tag/v0.8.1) · [What’s new](docs/releases/v0.8.1.md) · [Architecture](https://github.com/onassau/StreamCore/blob/develop/docs/architecture.md)

Android 10 or later. Free and open source. No ads, no tracking, no StreamCore account. In Dutch and English.

| | |
| --- | --- |
| **From file name to film** | Posters, backdrops, story, genres, ratings, cast, crew and related titles |
| **The whole series** | Films by year or by the timeline of the story, seasons with release dates |
| **Something to watch tonight** | Books that became films, anniversaries, popular, new and your own lists |
| **Careful with your data** | Never receives stream addresses, passwords or viewing history |

<img src="docs/images/showcase/film.webp" alt="Works alone, shines together. The same film in StreamCore without and with the Metadata Companion." width="100%">

### The same film, but now you know it

Your provider sends little more than a name. The Companion finds the film behind it and brings the poster, the story, the score and the people who made it. In doubt? StreamCore shows the candidates and remembers what you choose.

![Left the file name from a provider. Right the same film with poster, year, rating, cast and story.](docs/diagrams/tour/film.svg)

[How a match is made](docs/intelligent-matching.md)

<img src="docs/images/showcase/order.webp" alt="The whole story in the right order. A film series by release and by the timeline of the story." width="100%">

### The whole series, in the order of the story

Winter came out first, but the story starts in spring. For 79 well-known series the Companion knows both orders; every other film series works by year. The list of timelines keeps itself up to date, and one switch turns that off.

![Four films by release and the same four by the timeline of the story.](docs/diagrams/tour/order.svg)

[Where the order comes from](docs/film-series.md)

<img src="docs/images/showcase/books.webp" alt="From book to film. A list of writers, and the films and series based on the work of one of them." width="100%">

### From book to film

Pick one of 40 well-known writers, or search for another, and see what was made from their work. StreamCore marks what you already have.

![A writer and a shelf of books, and the films and series that came from them.](docs/diagrams/tour/books.svg)

[How the list is made](docs/lists.md)

<img src="docs/images/showcase/birthday.webp" alt="Out on this very day. Lists with films that turn ten, twenty-five or fifty today." width="100%">

### Anniversaries today

Films that came out exactly 10, 25 or 50 years ago today. Every day a different list, and a reason to finally watch that one classic. More to choose from: popular, new, upcoming, top rated, by genre, period or streaming service, and public lists by address.

![A calendar page of 26 December points to films of 2016, 2001 and 1976.](docs/diagrams/tour/birthday.svg)

[Lists](docs/lists.md) · [Lists in StreamCore](https://github.com/onassau/StreamCore/blob/develop/docs/external-discovery-collections.md)

<img src="docs/images/showcase/cast.webp" alt="Where do I know them from? The cast of a film with photos, and everything of one person." width="100%">

### “Where do I know them from?”

Everybody in the credits gets a face. Tap one, and StreamCore shows all their films and series, with a count of what you already have. Development version, with StreamCore from v0.8.5.

![Tap a face, see all the work, and how much of it you have.](docs/diagrams/tour/cast.svg)

[Cast and crew](https://github.com/onassau/StreamCore/blob/develop/docs/cast-and-crew.md)

<img src="docs/images/showcase/subtitles.webp" alt="Your language, even when the stream has none. A list of found subtitles, and the three sources with their switches." width="100%">

### Subtitles when the stream has none

OpenSubtitles.com, SubDL or Gestdown: switch on the ones you want. They receive a title, never your stream address. Development version, with StreamCore from v0.8.17.

![Choose your language, one tap finds subtitles, and they stand under the film.](docs/diagrams/tour/subtitles.svg)

[Subtitle sources](docs/subtitles.md) · [In StreamCore](https://github.com/onassau/StreamCore/blob/develop/docs/extra-subtitles.md)

<img src="docs/images/showcase/trailers.webp" alt="Trailers on your terms. The trailer sources, each with its own switch, and the optional proxy." width="100%">

### Trailers without the circus

Digital Digest and Internet Archive play inside StreamCore. The search runs in a list on your own device, so nobody sees what you look for. An optional SOCKS proxy such as Tor also hides your address. YouTube trailers open outside StreamCore, and only if you switch that on; its own terms, ads and tracking apply there.

![Fetch the list, search on the device, play one.](docs/diagrams/tour/trailers.svg)

[Trailers, privacy and coverage](https://github.com/onassau/StreamCore/blob/develop/docs/companion-trailers.md)

<img src="docs/images/showcase/privacy.webp" alt="You decide what it may look up. One setup page with a switch per source, and the page for your own token." width="100%">

### You hold the switches

Metadata and trailers have separate permissions, and every trailer source starts switched off. The Companion shows which app asks for access before you allow it, and you can take that back at any time. Your token is stored encrypted and never leaves for StreamCore.

![StreamCore asks with a title, the Companion asks the service, and stream addresses, passwords and history stay home.](docs/diagrams/tour/privacy.svg)

[Privacy in detail](#privacy-and-network) · [Connection between the apps](docs/headless-ipc.md)

<img src="docs/images/showcase/demo.webp" alt="No token? Try it anyway. The demo switch in the Companion and the filled catalog in StreamCore." width="100%">

### Try it without a token

The Companion holds its own [demo data](Demo-data/README.md): 49 films and 15 series with cast, film series, lists and a trailer. All of it is fictional, and nothing goes over the internet. The panels on this page show exactly that demo.

![No token and no internet, and still 49 films and 15 series.](docs/diagrams/tour/demo.svg)

With your own token as well, demo titles stay on your device and all others are looked up as usual. [How the demo works](https://github.com/onassau/StreamCore/blob/develop/docs/demo-provider.md)

## And there is more

| | |
| --- | --- |
| [IMDb ratings](docs/imdb-ratings.md) (development) | The score and votes of IMDb, off by default. In StreamCore you choose whether IMDb or TMDB comes first |
| [Cast and crew with photos](https://github.com/onassau/StreamCore/blob/develop/docs/cast-and-crew.md) (development) | A photo with everybody in the credits, and all films and series of the person you tap, with StreamCore v0.8.5 |
| [Every collection of a film](docs/film-series.md#how-it-stays-correct) (development) | A prequel is part of the whole series and of a smaller collection; StreamCore shows both, from v0.9.2 (build 146) |
| [Extra subtitles](docs/subtitles.md) (development) | Subtitles in your language when the stream has none, from OpenSubtitles.com, SubDL or Gestdown. Every source is off until you switch it on; with StreamCore v0.8.17 |
| [Season schedules](docs/headless-ipc.md) | Seasons, episodes and release dates, so StreamCore shows what is missing and what is coming |
| [Setup with StreamCore](docs/headless-ipc.md) | One short page during the first start: identity, metadata and trailers |
| [Careful with the service](docs/headless-ipc.md) | At least 300 ms between requests, at most 240 a minute, slower at once when the service asks |
| Dashboard | What is ready and what is not; light, dark or system theme |

## Get started

<img src="docs/images/showcase/start.webp" alt="Pair once, enjoy every evening. The welcome page of the Companion, and the dashboard that shows what is ready." width="100%">

A few short steps, and one page that shows what is ready.

![Install next to StreamCore, confirm once who is asking, use your own token or the demo.](docs/diagrams/tour/start.svg)

1. Install [StreamCore](https://github.com/onassau/StreamCore/releases/tag/v0.8.1) and this [Companion](https://github.com/onassau/StreamCore-MetadataCompanion/releases/tag/v0.8.1). Choose the tour in StreamCore, or open Settings → Add-ons → Metadata and pair. Check the app and signature that the Companion shows.
2. For your own catalog, create a free API Read Access Token in your [TMDB account settings](https://www.themoviedb.org/settings/api) and enter it in the Companion. Never share it in a chat, log or screenshot.
3. Add the official logo as PNG from [TMDB logos and attribution](https://www.themoviedb.org/about/logos-attribution) (at most 512 KiB) and confirm that your use fits the [terms](https://developer.themoviedb.org/docs/faq). Without this, live lookup stays off.
4. Open a film, or switch on automatic metadata in StreamCore. Trailers are paired separately under Add-ons → Trailers.

You can revoke the pairing or delete the token in the Companion. Metadata that StreamCore already saved is removed in StreamCore.

## Versions

<!-- versions -->
| App | Signed release | Development version | Test build |
| --- | --- | --- | --- |
| [StreamCore](https://github.com/onassau/StreamCore/tree/develop) | [v0.8.1 (build 113)](https://github.com/onassau/StreamCore/releases/tag/v0.8.1) | [see its develop branch](https://github.com/onassau/StreamCore/tree/develop#versions) | [latest from develop](https://github.com/onassau/StreamCore/actions/workflows/android.yml?query=branch%3Adevelop+is%3Asuccess) |
| [Metadata Companion](https://github.com/onassau/StreamCore-MetadataCompanion/tree/develop) | [v0.8.1 (build 22)](https://github.com/onassau/StreamCore-MetadataCompanion/releases/tag/v0.8.1) | **v0.8.6 (build 28)** | [latest from develop](https://github.com/onassau/StreamCore-MetadataCompanion/actions/workflows/android.yml?query=branch%3Adevelop+is%3Asuccess) |
| [Synced Devices Mesh](https://github.com/onassau/StreamCore-SyncedDevicesMesh/tree/develop) | [v0.8.1 (build 22)](https://github.com/onassau/StreamCore-SyncedDevicesMesh/releases/tag/v0.8.1) | [see its develop branch](https://github.com/onassau/StreamCore-SyncedDevicesMesh/tree/develop#versions) | [latest from develop](https://github.com/onassau/StreamCore-SyncedDevicesMesh/actions/workflows/android.yml?query=branch%3Adevelop+is%3Asuccess) |
<!-- /versions -->

![Tested, then signed after approval by the owner, then an update for your installed app.](docs/diagrams/tour/versions.svg)

A test build is a debug build, not a release. Open the newest successful run and download the APK under **Artifacts**; this needs a GitHub login. From v0.8.3 it installs as a separate app, **Metadata Companion Test**, next to the release, and starts empty: add your own token and logo there and choose it in StreamCore under Add-ons. All test builds have [the same test signature](docs/continuous-security.md#test-builds), so a newer one installs over an older one and keeps your data. An older test build with a temporary signature has to be removed once. Removing the installed app also deletes its local data.

**Latest signed release: v0.8.1 (build 22), 26 December 2026.** Signing, certificate check, emulator upgrade from v0.8.0 and security scans succeeded. Lists, film series and trailers still need testing on a physical phone. [Release notes](docs/releases/v0.8.1.md) · [All releases](https://github.com/onassau/StreamCore-MetadataCompanion/releases)

Made for StreamCore v0.8.1; v0.8.0 works too. Older StreamCore versions miss features: film series need v0.7.8, season schedules v0.7.1, lists v0.7.0 and trailers v0.6.15. [Compatibility per build](https://github.com/onassau/StreamCore/blob/develop/docs/compatibility.md)

> The panels show the real apps on a test system, with demo data; the drawn pictures are illustrations.

## Privacy and network

The Companion holds your API token with AES-256-GCM and the Android Keystore. It sends title, kind, year and language, and the numbers of chosen titles, to the service. Never stream addresses, passwords or viewing history. Artwork comes from the service's own image server over HTTPS. There is no telemetry, and no live token in the automated tests.

With *Film series → Update timelines over the internet* on (the default), the app also fetches one public text file from GitHub, at most once a day. Nothing is sent along; GitHub sees your IP address. With *Ratings → Scores from IMDb* on (off by default), it fetches one file with all scores from IMDb, at most once a day, or once a week over mobile data. IMDb sees your IP address, never your titles. With a source under *Subtitle sources* on (all off by default), that source gets the title and the languages when subtitles are looked for; [what it learns](docs/subtitles.md#what-a-source-learns). External services have their own terms and privacy practices.

## Where the Companion is going — roadmap

![Now: lists, series and trailers. Next: tests on real phones. Later: devices share the lookups.](docs/diagrams/tour/roadmap.svg)

First tests on physical phones, then richer details and discovery. Later, paired devices should share what they looked up, so the service gets fewer requests. These are plans, not claims about the released APK. [Roadmap of all apps](https://github.com/onassau/StreamCore/blob/develop/docs/roadmap.md)

## For developers

Independent Android application, package `nl.streamcore.metadata.tmdb`. JDK 17, Android SDK 35, Gradle 8.9:

```sh
gradle :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Tests use synthetic data and need no token. Everything that knows TMDB lives here, outside StreamCore. Integration tests are pinned to StreamCore source `9440aa1305c6bd3688a1e3aed766c96a6df5ad77`.

[Headless IPC](docs/headless-ipc.md) · [Matching](docs/intelligent-matching.md) · [Lists](docs/lists.md) · [Film series](docs/film-series.md) · [Subtitles](docs/subtitles.md) · [Release policy](docs/migration.md) · [Screens and pictures](tools/render/README.md) · [Maintainer guide](AGENTS.md)

## Attribution and distribution

This application uses TMDB and the TMDB APIs but is not endorsed, certified, or otherwise approved by TMDB.

Information courtesy of IMDb (https://www.imdb.com). Used with permission. IMDb ratings are off until you switch them on, and are for personal, non-commercial use. No IMDb logo or branding is used.

The owner reviewed provider rights and attribution and authorized public source and APK distribution on 22 December 2026. This is the owner's documented decision, not an independent legal assessment or provider endorsement. Official TMDB branding is not bundled; use the approved logo that you import yourself. The separation from StreamCore is designed with F-Droid AntiFeatures in mind; no F-Droid approval or classification is claimed.

TMDB references: [authentication](https://developer.themoviedb.org/docs/authentication-application) · [search and details](https://developer.themoviedb.org/docs/search-and-query-for-details)

## Help

[Report a problem](https://github.com/onassau/StreamCore-MetadataCompanion/issues) · [StreamCore](https://github.com/onassau/StreamCore) · [Synced Devices Mesh](https://github.com/onassau/StreamCore-SyncedDevicesMesh)

Made by **oNassau**.
