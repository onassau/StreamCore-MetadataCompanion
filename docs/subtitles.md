# Subtitle sources

*Development version (v0.8.4), with StreamCore v0.8.17.* [Back to the README](../README.md)

<img src="images/showcase/subtitles.webp" alt="Your language, even when the stream has none. A list of found subtitles, and the three sources with their switches." width="100%">

Many streams have no subtitles in your language. Switch on a source here, and StreamCore finds them with one tap.

![Choose your language, one tap finds subtitles, and they stand under the film.](diagrams/tour/subtitles.svg)

The Companion can look for subtitles that a stream does not have. What the user sees, and when something happens by itself, stands in [extra subtitles](https://github.com/onassau/StreamCore/blob/develop/docs/extra-subtitles.md) of StreamCore. This page is about the sources.

| Source | What it has | What it needs |
| --- | --- | --- |
| [OpenSubtitles.com](https://www.opensubtitles.com) | Films and series, almost every language | A free account and an own API key. The service allows 5 subtitles a day with only a key, more with a login too, and most with a paid account |
| [SubDL](https://subdl.com) | Films and series, also whole seasons as one file | A free account and an own API key; up to 300 subtitles a day |
| [Gestdown](https://www.gestdown.info) | Series only; passes on the subtitles of Addic7ed | Nothing |

These are the limits that the services published on 28 December 2026; they can change. Searching does not count for OpenSubtitles.com, fetching does. The Companion shows what is left when the service tells it.

An own key per user is on purpose: one key for everybody would stand in public source code and share one limit.

## Setting up

1. Open the Companion → **Subtitle sources** (in Dutch **Ondertitelbronnen**), or the step with trailers and subtitles during the first start. Every source is off until you switch it on.
2. For OpenSubtitles.com: create a free account, then a key under *API consumers*. **Create a free key** opens that page. Fill in the key, and your user name and password if you want more per day.
3. For SubDL: create a free account and copy the key from its API page.
4. **Test source** tells whether the source answers and accepts the key. It fetches no subtitles, so nothing is used up.

The order of the sources, the languages and fetching by itself are set in StreamCore.

## What a source learns

A source sees your IP address and the title: the TMDB number, or else the name and year, with season and episode, and the languages. Never your IPTV account, or the name or address of your stream; the Companion does not get those from StreamCore.

- Key, user name, password and login token are encrypted with the Android Keystore. They go only to the service they belong to, over HTTPS. The file itself comes from another server, which gets none of them.
- Changing or removing a key also removes the stored login.
- A login that is refused is not tried again until you change it or test the source. A login that expired is renewed once.
- A source that is off is not asked, and StreamCore does not hear that it exists. Each source has its own terms and privacy practices.

## How a source is asked

| | OpenSubtitles.com | SubDL | Gestdown |
| --- | --- | --- | --- |
| Found by | TMDB number, otherwise the name with the same title and year | TMDB number, otherwise the name with the same title and year | The name of the series, exact |
| Languages in one request | All | One, because the answer does not name the language | One |
| File | Text | ZIP; the right episode is chosen, a film in two halves is refused | Text |

Limits hold for every answer: 512 KB for a file, a bounded ZIP, and 2 MB of text. A file is only accepted when it holds real subtitles in SRT or WebVTT. Files that are not UTF-8 are read with the character set that belongs to the language. The contract is `subtitles.v1`, see [headless IPC](headless-ipc.md#subtitles-subtitlesv1-v084).

## Demo

With the demo on, every demo title has invented subtitles in five languages, without a key and without internet.

## Tested, and what is open

Unit tests use invented answers for all three sources. **Open: a real account at each source.** The build environment cannot reach them, so their real answers were not seen; the implementation follows their published interface.
