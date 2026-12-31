# Trailers

<img src="../images/showcase/trailers.webp" alt="Trailers on your terms. A film page, and the trailer sources with a switch each." width="100%">

Watch a trailer without leaving the app. Every source is off until you switch it on.

## Switching on trailers

1. In the Companion, open **Trailer sources** and switch on a source. **Test source and fetch list** shows whether it works.
2. In StreamCore, open **Settings > Add-ons > Trailers**, switch on external trailers and pair the Companion. This is a permission apart from film information.

You are done when the details of a film show a trailer. The best one is on top.

## How it stays private

Your device fetches the public list of a source and searches in it by itself. This works on top of the [local foundation](https://github.com/onassau/StreamCore/blob/develop/docs/history/uat-v067-foundation.md). No web view, tracker, advertising or P2P is used anywhere in this path. Since Core v0.7.8 and Companion v0.5.0-alpha, [YouTube](#youtube) trailers can open outside StreamCore when the user chooses that.

![A trailer without exposing your search](../diagrams/companion-trailers.svg)

## Who sees what

| Party | Receives |
| --- | --- |
| StreamCore Core | Titles and source labels, and a temporary `content://` stream. Core opens no connection to a trailer source. |
| Trailer source, list update | IP address and the fact that its public list is fetched (at most daily while in use). No title, year or identifier. |
| Trailer source, playback | IP address and the trailer that is played. |
| Existing metadata service | At most one extra detail request per confirmed title, to learn the English/original title. Only with metadata already configured and paired. |

With a SOCKS proxy configured in the extension (for example Tor through Orbot), sources see the proxy address instead. Names are resolved by the proxy, and a missing proxy means no connection: there is no direct fallback. This applies to trailer traffic, not to metadata.

## Sources and measured coverage (24 December 2026)

| Source | List | Strength |
| --- | --- | --- |
| Digital Digest (PeerTube) | 1,151 trailers, about 6 MB on first fetch, then one page | Releases since early 2024 |
| Internet Archive | 10,273 trailers, about 1 MB | Older and classic films, some recent |

A hand-picked panel of 71 titles gave 53 with a trailer (75%): 26 from the first source, 42 from the second. The matches were read once by hand and no wrong title was seen. This is an indication, not a coverage promise; the panel leans towards well-known English titles. All three Dutch films in it, and older series such as Breaking Bad, had none.

Rejected: the iTunes Search API, which returned no films for any tested query.

Rights differ per upload and are often not stated by the source. Trailers are therefore streamed only: there is no download or offline option.

## YouTube

**Owner decision, 25 December 2026.** YouTube trailers are no longer played by our apps. The user can choose in the Companion to open them outside StreamCore: in the YouTube app when it is installed, otherwise in the browser. This replaces the in-app playback of Companion v0.4.0-alpha. It follows the [separation principle](https://github.com/onassau/StreamCore/blob/develop/AGENTS.md#non-negotiable-architecture).

1. The choice is off by default and is part of the Companion's onboarding, pairing screen and dashboard. An earlier choice for in-app playback does not count as this choice.
2. When it is off, the Companion tells Core nothing about it. Core shows no YouTube row, source or hint.
3. When it is on, the metadata service that already recognized the title names its trailers: a name, a language and a video key. Without paired metadata there are no YouTube trailers. YouTube itself is not contacted.
4. Core shows such a row with "opens outside StreamCore". After a tap the Companion makes the link and gives Core an opaque handover. Android decides which app opens it. Core never receives the address.

**Where the link comes from.** Neither app contains a YouTube address. The metadata service only gives a video key, so the Companion reads the way a link is written from [Wikidata](https://www.wikidata.org/wiki/Property:P1651), the public catalog, on first use and then once a month. Wikidata sees the IP address (or that of the proxy) and a fixed client name, never a title or video. The last good format is kept when Wikidata does not answer. Because anyone can edit Wikidata, a format is accepted only when it is the single preferred one, uses HTTPS and points to a domain named after the service.

| Party | Learns |
| --- | --- |
| StreamCore Core | Trailer name, language, source label, and that it opens elsewhere |
| Metadata service | The recognized title, as before |
| Wikidata | That a client reads one public property |
| YouTube | Nothing until you tap. Then what its own app or site collects, including your IP address |

Known limits:

- YouTube's own terms, advertisements and tracking apply after opening. The Companion says this at the switch. The SOCKS proxy does not cover it.
- These trailers do not play inside StreamCore or while swiping. Digital Digest, Internet Archive and your own files still do; the main trailer button prefers them.
- An older Core does not ask for links and does not get them. An older Companion does not offer them.
- Opening on a physical phone is **not proven** yet. Tests use synthetic services. The Wikidata format was read once on 25 December 2026.

## Related

[Privacy](../guide/privacy.md) · [Troubleshooting](../guide/troubleshooting.md#trailers-and-subtitles) · [The connection with StreamCore](../technical/headless-ipc.md)
