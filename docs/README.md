# Metadata Companion handbook

[What the Companion does, in pictures](../README.md) · [What changed](../CHANGELOG.md) · [Handbook of StreamCore](https://github.com/onassau/StreamCore/blob/develop/docs/README.md)

This handbook reads from front to back: first you install and connect the Companion, then you discover what it adds, then you look up a switch or solve a problem. The last two chapters are for people who want to know how it works inside.

![StreamCore asks with a title, the Companion asks the service, and stream addresses, passwords and history stay home](diagrams/tour/privacy.svg)

## 1. Getting started

| Page | You learn |
| --- | --- |
| [Installing and connecting](guide/installation.md) | Download, connect with StreamCore, your free key, test builds |
| [Trying the demo](https://github.com/onassau/StreamCore/blob/develop/docs/guide/demo.md) | Look around without a key and without internet |

## 2. Everything it adds

| Page | You learn |
| --- | --- |
| [Film information](features/film-information.md) | Posters, stories, and recognising the same film under another name |
| [Ratings](features/ratings.md) | Which score counts |
| [Ratings from IMDb](features/imdb-ratings.md) | A second source with more votes |
| [Cast and crew](features/cast-and-crew.md) | Everything of one person, and what you have of it |
| [Film series and collections](features/film-series.md) | By year, by the story or your own order |
| [Lists](features/lists.md) | Popular, new and public lists, compared with your catalog |
| [Writers and anniversaries](features/books-and-anniversaries.md) | From book to film, and out on this day |
| [Seasons and the release calendar](features/calendar.md) | What is missing and what is coming |
| [Trailers](features/trailers.md) | Sources, YouTube and hiding your address |
| [Extra subtitles](features/extra-subtitles.md) | Your language, also when the stream has none |
| [Subtitle sources](features/subtitle-sources.md) | The three sources and what they need |

## 3. Settings and help

| Page | You learn |
| --- | --- |
| [All settings](guide/settings.md) | Every switch, here and in StreamCore |
| [Privacy](guide/privacy.md) | What each source gets to see |
| [Troubleshooting](guide/troubleshooting.md) | A symptom, the cause and what to do |
| [Which versions work together](https://github.com/onassau/StreamCore/blob/develop/docs/compatibility.md) | StreamCore and the add-ons, per build |

## 4. How it works

| Page | Explains |
| --- | --- |
| [The connection with StreamCore](technical/headless-ipc.md) | What the two apps ask each other, and the limits |
| [Where film series come from](technical/film-series.md) | The timelines, and how they stay correct |
| [How lists work in StreamCore](https://github.com/onassau/StreamCore/blob/develop/docs/technical/external-discovery-collections.md) | From a list to your own bundles |
| [Architecture of StreamCore](https://github.com/onassau/StreamCore/blob/develop/docs/technical/architecture.md) | How the parts belong together |

## 5. Building along

| Page | Explains |
| --- | --- |
| [Building the Companion](development/building.md) | Tools, tests, pictures |
| [Branches](branches.md) | Names and the way to `develop` and `main` |
| [Security checks](continuous-security.md) | What is scanned before anything is published |
| [Signing and the move from StreamCore](development/migration.md) | Release rules and the origin of this repository |
| [Rights and attribution](development/attribution.md) | TMDB, IMDb and distribution |
| [Archive](history/README.md) | Older designs, kept as a record |

Something wrong or missing on a page? [Tell us](https://github.com/onassau/StreamCore-MetadataCompanion/issues).
