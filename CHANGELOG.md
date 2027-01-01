# Metadata Companion changelog

Newest version first. Every heading says whether it is a signed release or a version in development. New here? The [README](README.md) shows what the app does.

## v0.8.7 — Time to choose (signed release · build 29)

Published on 1 January 2027. [Release notes](docs/releases/v0.8.7.md)

- **Results stay while you choose.** When StreamCore looked up another film in the background, the results you were choosing from were gone: "Search results expired". Every request now keeps its own results for five minutes.

Works with StreamCore from build 162. StreamCore build 178 solves the same problem from its side, so updating one of the two is enough. Not tried on a phone yet.

## v0.8.6 — Titles you can read (signed release · build 28)

Published on 31 December 2026. This release also contains v0.8.2 to v0.8.5, which had no release of their own. [Release notes](docs/releases/v0.8.6.md)

- **A title and poster in English** when a film has no translation in your language, instead of the original name in another script.
- **Version and build at the top of the app** (build 28), so you know at once what you have.

Works with StreamCore from build 162. [Release notes](docs/releases/v0.8.6.md)

## v0.8.5 — Every collection of a film (development · build 26)

- **A prequel belongs to two collections**: the whole series and a smaller one. StreamCore shows both, from v0.9.2 (build 146).
- The newest Hunger Games film is in its timeline.

[How film series work](docs/features/film-series.md)

## v0.8.4 — Subtitles in your language (development · build 25)

- **Three subtitle sources**: OpenSubtitles.com, SubDL and Gestdown. Each has its own switch, and all of them start off.
- **A source sees a title, never your stream.**

Needs StreamCore v0.8.17 (build 133). [Subtitle sources](docs/features/subtitle-sources.md)

## v0.8.3 — Everybody in the credits (development · build 24)

- **Photos of the cast and crew**, and all films and series of the person you tap.

Needs StreamCore v0.8.5 (build 121). [Cast and crew](docs/features/cast-and-crew.md)

## v0.8.2 — IMDb ratings (development · build 23)

- **The score and votes of IMDb**, off by default. In StreamCore you choose which source comes first.

Needs StreamCore v0.8.4 (build 120). [IMDb ratings](docs/features/imdb-ratings.md)

## v0.8.1 — A smaller app (signed release · build 22)

26 December 2026.

- **The same functions in a much smaller download.**
- **A personal note** closes the overview, with a button to support the project. Voluntary, and it unlocks nothing.

It installs over v0.8.0 and keeps your settings. [Release notes](docs/releases/v0.8.1.md)

## v0.8.0 — From book to film, and anniversaries today (signed release · build 21)

26 December 2026.

- **From book to film**: choose a writer and see the films and series made from their work.
- **Anniversaries today**: films that came out exactly 10, 25 or 50 years ago.
- Also new since the previous signed release: lists, film series, season schedules, more trailers, the demo, and Dutch or English.

[Release notes](docs/releases/v0.8.0.md)

## v0.7.0-alpha — Connected on one page (development · build 20)

- **One short page** connects the Companion with StreamCore during the first start.
- **Dutch or English**, following StreamCore, and faster lookups.

## v0.6.2-alpha — One development line (development · build 19)

- All separate builds became one.

## v0.6.1-alpha — Timelines that keep up (development · build 18)

- **Film series are updated without a new app.** A changed timeline arrives within a day.

## v0.6.0-alpha — A demo without a token (development · build 17)

- **Demo data inside the app**: films, series, cast, lists and a trailer, all invented and without internet.

## v0.5.0-alpha — Film series (development · build 16)

- **The films of a series in order**, by year or by the timeline of the story.
- YouTube trailers open in YouTube or your browser, only when you allow it.

## v0.4.0-alpha — A third trailer source (development · build 15)

- **YouTube as an optional source**, off by default.

## v0.3.0-alpha — Seasons on a calendar (development · build 14)

- **Season schedules** with release dates, and more filters for lists.

## v0.2.0-alpha — Where can I watch it? (development · build 13)

- **Lists per streaming service**, with the name of who supplies that information.

## v0.1.8-alpha — Trailers (development · build 12)

- **Two trailer sources**, Digital Digest and Internet Archive, both off by default. The search happens on your device.

[Release notes](docs/releases/v0.1.8-alpha.md)

## v0.1.7-alpha — The first signed release (signed release · build 11)

22 December 2026.

- **Looks up at a pace the service allows**, and slows down when it asks.
- A new icon and name.

[Release notes](docs/releases/v0.1.7-alpha.md)

## v0.1.6-alpha — A guided start (development · build 7)

- **Five short steps** at the first start, and a dashboard that shows what is ready.

[Release notes](docs/releases/v0.1.6-alpha.md)

## v0.1.5-alpha — An app of its own (development · build 6)

- The Companion left the StreamCore repository and became an independent app.

[Release notes](docs/releases/v0.1.5-alpha.md)
