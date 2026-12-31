<img src="docs/images/showcase/hero.webp" alt="From file name to film. A list with anniversaries, a film page and the dashboard of the Companion." width="100%">

# StreamCore Metadata Companion

**Your provider sends a file name. This add-on brings the film.**

[![Signed release](docs/badges/release.svg)](https://github.com/onassau/StreamCore-MetadataCompanion/releases/tag/v0.8.6)
[![Development version](docs/badges/development.svg)](https://github.com/onassau/StreamCore-MetadataCompanion/tree/develop)
[![Android CI (develop)](https://github.com/onassau/StreamCore-MetadataCompanion/actions/workflows/android.yml/badge.svg?branch=develop)](https://github.com/onassau/StreamCore-MetadataCompanion/actions/workflows/android.yml)
[![Companion integration (develop)](https://github.com/onassau/StreamCore-MetadataCompanion/actions/workflows/companion-integration.yml/badge.svg?branch=develop)](https://github.com/onassau/StreamCore-MetadataCompanion/actions/workflows/companion-integration.yml)

An add-on for [StreamCore](https://github.com/onassau/StreamCore/tree/develop#readme). It gives your films and series what a file name does not: a poster, the story, a score, the faces of the cast, the other films of the series, a trailer and subtitles. You choose what it may look up. For Android phones and tablets, version 10 or later. Free and open source, in English and Dutch.

<!-- version -->
| | Stable | In development |
| --- | --- | --- |
| Branch | [`main`](https://github.com/onassau/StreamCore-MetadataCompanion/tree/main) | [`develop`](https://github.com/onassau/StreamCore-MetadataCompanion/tree/develop) |
| Version | **v0.8.6** (build 28) | **v0.8.6** (build 28) |
| Get it | [**Download the app**](https://github.com/onassau/StreamCore-MetadataCompanion/releases/tag/v0.8.6) | [Test build](https://github.com/onassau/StreamCore-MetadataCompanion/actions/workflows/android.yml?query=branch%3Adevelop+is%3Asuccess) |
| What’s new | [Changes in v0.8.6](CHANGELOG.md#v086--titles-you-can-read-signed-release--build-28) | [Changes in v0.8.6](CHANGELOG.md#v086--titles-you-can-read-signed-release--build-28) |
<!-- /version -->

New here? Go to [Get started](#get-started). Test builds install next to the stable app: [how that works](docs/guide/installation.md#test-builds).

| | |
| --- | --- |
| **From file name to film** | Poster, story, score, cast and related titles |
| **The whole series** | Films in the right order, and the date of the next episode |
| **Something to watch tonight** | Popular, new, by writer, or out on this very day |
| **Careful with your data** | It never gets your passwords, stream addresses or viewing history |

## What the Companion adds

<img src="docs/images/showcase/film.webp" alt="Works alone, shines together. The same film in StreamCore without and with the Metadata Companion." width="100%">

### The same film, but now you know it

On the left what your provider sends. On the right the same film with the Companion: the story, the score, the running time and the people who made it. It also knows that *Asphalt King* and *Le Roi de l'asphalte* are one film, so StreamCore can put versions in other languages on one card. Not sure? Then StreamCore asks you once, and remembers.

![Left the file name from a provider. Right the same film with poster, year, rating, cast and story.](docs/diagrams/tour/film.svg)

[Read more about film information](docs/features/film-information.md) · In StreamCore: **Settings > Metadata, trailers and processes > Get metadata**

<img src="docs/images/showcase/ratings.webp" alt="The score you trust, on top. A film with its score and votes, and the order of the sources." width="100%">

### The score you trust, on top

Every film shows one score, with the number of votes. Use more than one source? Put your favorite first. The next one fills the gaps. Scores from IMDb are off until you want them.

![Switch on your sources, put them in order, and every film shows one score.](docs/diagrams/tour/ratings.svg)

[Read more about ratings](docs/features/ratings.md) · In the Companion: **Ratings**

<img src="docs/images/showcase/cast.webp" alt="Where do I know them from? The cast of a film with photos, and everything of one person." width="100%">

### “Where do I know them from?”

Tap the face. You see all their films and series, and how many of them you already have.

![Tap a face, see all the work, and how much of it you have.](docs/diagrams/tour/cast.svg)

[Read more about cast and crew](docs/features/cast-and-crew.md) · In StreamCore: the details of a film, under **Cast** and **Crew**

<img src="docs/images/showcase/order.webp" alt="The whole story in the right order. A film series by release and by the timeline of the story." width="100%">

### The whole series, in the order of the story

The film that came out first is not always where the story starts. For 79 well-known series you choose between the year and the timeline. Every other film series goes by year. You see at once which film you miss, and you can make your own order.

![Four films by release and the same four by the timeline of the story.](docs/diagrams/tour/order.svg)

[Read more about film series](docs/features/film-series.md) · In StreamCore: **Settings > Preferences > Film series**

<img src="docs/images/showcase/lists.webp" alt="What shall we watch tonight? Lists that change by themselves, and the Discover page." width="100%">

### What shall we watch tonight?

Popular this week, new in the cinema, by genre, by period or by streaming service. Every list shows which titles you already have, so you never pick something you cannot play.

![Pick a list, your device compares it with your catalog, and you see what you can play.](docs/diagrams/tour/lists.svg)

[Read more about lists](docs/features/lists.md) · In StreamCore: the compass icon, then **Discover lists**

<img src="docs/images/showcase/birthday.webp" alt="Out on this very day. Lists with films that turn ten, twenty-five or fifty today." width="100%">

### Anniversaries today

Films that came out exactly 10, 25 or 50 years ago today. Every day another list, and a good reason to finally watch that one classic.

![A calendar page of 26 December points to films of 2016, 2001 and 1976.](docs/diagrams/tour/birthday.svg)

[Read more about anniversaries](docs/features/books-and-anniversaries.md) · In StreamCore: **Discover lists > Anniversaries today**

<img src="docs/images/showcase/books.webp" alt="From book to film. A list of writers, and the films and series based on the work of one of them." width="100%">

### From book to film

Loved the book? Choose one of 40 well-known writers, or search for another one, and see what was made from their work.

![A writer and a shelf of books, and the films and series that came from them.](docs/diagrams/tour/books.svg)

[Read more about books](docs/features/books-and-anniversaries.md) · In StreamCore: **Discover lists > From book to film**

<img src="docs/images/showcase/calendar.webp" alt="When is the next episode? The release calendar, and a series page." width="100%">

### When is the next episode?

The Companion knows the seasons and their dates. StreamCore shows which episodes you have, which are missing, and when the next one comes out. The series you follow stand together in one calendar.

![Your season, the date of the next episode, and the episode once your provider has it.](docs/diagrams/tour/calendar.svg)

[Read more about seasons and the calendar](docs/features/calendar.md) · In StreamCore: the compass icon, then **Release calendar**

<img src="docs/images/showcase/trailers.webp" alt="Trailers on your terms. The trailer sources, each with its own switch, and the optional proxy." width="100%">

### Trailers without the circus

A trailer before you choose, without ads around it. Every source has its own switch and starts off. You search in a list on your own device, so nobody sees what you look for. Trailers on YouTube open outside StreamCore, only if you allow it; YouTube's own ads and tracking apply there.

![Fetch the list, search on the device, play one.](docs/diagrams/tour/trailers.svg)

[Read more about trailers](docs/features/trailers.md) · In the Companion: **Trailer sources**

<img src="docs/images/showcase/subtitles.webp" alt="Your language, even when the stream has none. A list of found subtitles, and the three sources with their switches." width="100%">

### Subtitles when the stream has none

The film has no subtitles in your language? The Companion looks for them, and StreamCore shows them, on the TV too. Three sources, each with its own switch. They see a title, never what you stream.

![Switch on a source, the Companion asks for a title and a language, and the subtitles stand under the film.](docs/diagrams/tour/subtitles.svg)

[Read more about extra subtitles](docs/features/extra-subtitles.md) · In the Companion: **Subtitle sources**. In StreamCore: **Settings > Preferences > Extra subtitles**

## Everything it can do

| Feature | Where you switch it on or find it |
| --- | --- |
| [Posters, stories and details](docs/features/film-information.md) | StreamCore: **Settings > Metadata, trailers and processes > Get metadata** |
| [Ratings](docs/features/ratings.md), also [from IMDb](docs/features/imdb-ratings.md) | Companion: **Ratings**. Order: StreamCore, **Get metadata** |
| [Cast and crew with photos](docs/features/cast-and-crew.md) | The details of a film or series |
| [Film series and collections](docs/features/film-series.md) | StreamCore: **Settings > Preferences > Film series** |
| [Lists](docs/features/lists.md) | StreamCore: the compass icon, **Discover lists** |
| [Writers and anniversaries](docs/features/books-and-anniversaries.md) | StreamCore: the compass icon, **Discover lists** |
| [Seasons and the release calendar](docs/features/calendar.md) | StreamCore: the compass icon, **Release calendar** |
| [Trailers](docs/features/trailers.md) | Companion: **Trailer sources**. StreamCore: **Settings > Add-ons > Trailers** |
| [Hide your address while fetching trailers](docs/features/trailers.md) | Companion: **Hide IP address** |
| [Extra subtitles](docs/features/extra-subtitles.md) | Companion: **Subtitle sources** |
| Light, dark or the colors of your device | Companion: **Appearance** |

## Get started

<img src="docs/images/showcase/start.webp" alt="Pair once, enjoy every evening. The welcome page of the Companion, and the dashboard that shows what is ready." width="100%">

You need StreamCore and a few minutes, once.

![Install next to StreamCore, confirm once who is asking, use your own token or the demo.](docs/diagrams/tour/start.svg)

1. **Install.** Put [the Companion](https://github.com/onassau/StreamCore-MetadataCompanion/releases/tag/v0.8.6) next to [StreamCore](https://github.com/onassau/StreamCore/releases/tag/v0.9.3).
2. **Connect.** StreamCore finds the add-on and asks you once whether to trust it.
3. **Add your free key.** The film information comes from TMDB, a public film database. You make a free account there and paste the key in the Companion. [Step by step](docs/guide/installation.md)

<img src="docs/images/showcase/demo.webp" alt="No token? Try it anyway. The demo switch in the Companion and the filled catalog in StreamCore." width="100%">

### Try it without a key

Look around first? Switch on the demo. The Companion has 49 invented films and 15 series inside, with cast, film series, lists and a trailer. Nothing goes over the internet.

![No token and no internet, and still 49 films and 15 series.](docs/diagrams/tour/demo.svg)

[Read more about the demo](https://github.com/onassau/StreamCore/blob/develop/docs/guide/demo.md)

## Latest release notes

**v0.8.6 (build 28), stable, 31 December 2026**

Everything since v0.8.1 in one release:

- Subtitles in your language from three sources.
- Photos of the cast and crew, and all films and series of the person you tap.
- The score and votes of IMDb.
- Every collection of a film, also the smaller one.
- A title and poster in English when a film has none in your language.

[The full release notes](docs/releases/v0.8.6.md). The release before this one is [v0.8.1](docs/releases/v0.8.1.md).

New functions are tested automatically with invented titles. Development versions were used on one real phone; the release itself was tested on emulators only. [All changes, version by version](CHANGELOG.md)

## Privacy

<img src="docs/images/showcase/privacy.webp" alt="You decide what it may look up. One setup page with a switch per source, and the page for your own token." width="100%">

The Companion asks for a title, never tells who you are, and never knows what you stream. No ads, no tracking, no StreamCore account. Your key is stored encrypted on your device.

![StreamCore asks with a title, the Companion asks the service, and stream addresses, passwords and history stay home.](docs/diagrams/tour/privacy.svg)

[What each source gets to see](docs/guide/privacy.md)

## The handbook

| Chapter | For |
| --- | --- |
| [1. Getting started](docs/README.md#1-getting-started) | Installing, your key, connecting with StreamCore |
| [2. Everything it adds](docs/README.md#2-everything-it-adds) | One page per feature |
| [3. Settings and help](docs/README.md#3-settings-and-help) | Every switch, privacy, and what to do when something fails |
| [4. How it works](docs/README.md#4-how-it-works) | The technical side, for the curious |
| [5. Building along](docs/README.md#5-building-along) | For developers |

[StreamCore](https://github.com/onassau/StreamCore/tree/develop#readme) · [Synced Devices Mesh](https://github.com/onassau/StreamCore-SyncedDevicesMesh/tree/develop#readme) · [Offline Travel Cinema](https://github.com/onassau/StreamCore-OfflineTravelCinema/tree/develop#readme) · [Which versions work together](https://github.com/onassau/StreamCore/blob/develop/docs/compatibility.md) · [Report a problem](https://github.com/onassau/StreamCore-MetadataCompanion/issues) · [Support the project](https://github.com/onassau/StreamCore/blob/develop/SUPPORT.md)

## Attribution

This application uses TMDB and the TMDB APIs but is not endorsed, certified, or otherwise approved by TMDB. Official TMDB branding is not included; you import the approved logo yourself.

Information courtesy of IMDb (https://www.imdb.com). Used with permission. IMDb ratings are off until you switch them on, and are for personal, non-commercial use. No IMDb logo or branding is used.

[More about rights and distribution](docs/development/attribution.md)

> The panels show the real apps with invented titles; the drawn pictures are illustrations.

Made by **oNassau**.
