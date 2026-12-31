# Extra subtitles

<img src="../images/showcase/subtitles.webp" alt="Your language, even when the stream has none. A list of found subtitles, and the preferences." width="100%">

No subtitles in the stream? Choose your language once, and find them with one tap.

![Choose your language, one tap finds subtitles, and they stand under the film.](../diagrams/tour/subtitles.svg)

Many streams have no subtitles, or not in your language. StreamCore can get them through the Metadata add-on and show them over the picture, on this device and on a TV.

| Choose with flags and filters | Your preferences |
| --- | --- |
| ![List of subtitles with flags, language chips and filters](../images/subtitles-finder.webp) | ![Settings for automatic fetching, kind, size and sources](../images/subtitles-settings.webp) |

*Invented titles and subtitles of the demo.*

## Getting subtitles

1. **Switch a source on once**, in the Metadata Companion under **Subtitle sources**. All sources are off at first.
2. **From then on it goes by itself.** A film or episode without subtitles in your language gets them after it starts. The player shows for a moment which ones.
3. **Or choose yourself**: **Subtitles > Find extra subtitles** in the player and on the remote of the TV, or **Extra subtitles** in the three dots of a film, a stream or an episode, before it starts.
4. In the list you pick up to four languages by their flag. Filters: without descriptions of sounds (SDH / CC), machine translations too, only parts in another language, and one source. The one that fits your stream best is marked.

A choice by hand is remembered for that stream. **Off** or **Take away** is remembered as well; **Automatic / preference** undoes it.

## The sources

Which sources there are, what they need and what they allow is part of the add-on: [subtitle sources of the Metadata Companion](https://github.com/onassau/StreamCore-MetadataCompanion/blob/develop/docs/features/subtitle-sources.md). StreamCore only shows their names, what is left for today when that is known, and the order you choose.

## When it does something by itself

Only when **Fetch automatically** is on (it is), a source is on in the add-on, and subtitles are not off for the profile. The languages are **Subtitles 1 and 2** of the player settings; without a choice the language of the app.

| Situation | What happens |
| --- | --- |
| The stream has subtitles in the language | Those are used |
| The sound is in the language | Nothing |
| The provider says in the title that it has subtitles in the language, also burned in | Nothing |
| The provider only puts a label such as "NL" on it | Extra subtitles; such a label does not prove that there are any |
| The sound is unknown and the film was made in the language | Nothing |
| The title had extra subtitles before | The same ones, without the network |
| Otherwise | The best one is fetched, never one for only the parts in another language |

The order: your language, a person before a machine, your wish about descriptions of sounds, how well the release fits the name of the stream, the order of the sources, and how often it was fetched. A different cut of the film can still have another timing. That is why it can be moved in steps of half a second.

## On the TV

The TV gets them together with the film. StreamCore waits at most 20 seconds, and **Start now without subtitles** skips that. On most TVs another choice during the film restarts it briefly at the same place, like a file you choose yourself. FCast shows no separate subtitles, so nothing is fetched there. This works for a stream of the provider too, whose own subtitles StreamCore cannot send. See [streaming to a TV](https://github.com/onassau/StreamCore/blob/develop/docs/features/stream-to-tv.md).

## Privacy and storage

- StreamCore gives the add-on the title, the year, season and episode number, the languages, and the identifier that the add-on gave earlier. **Never the name or address of the stream, or the account.** The comparison with the name of the stream happens in StreamCore.
- The add-on asks only sources that are on. Such a source sees the IP address and which title it is about.
- Chosen subtitles are stored encrypted on this device, per profile, at most 120 titles; those used longest ago go first. **Clear stored subtitles** removes them all.

## Limits

- It needs Companion v0.8.4 and StreamCore v0.8.17 or later. Released on 31 December 2026 with v0.8.6 and StreamCore v0.9.3.
- Real accounts at the sources were not part of the automated tests. [What is open](subtitle-sources.md#tested-and-what-is-open)

## Related

[Subtitle sources](subtitle-sources.md) · [Watching and the player](https://github.com/onassau/StreamCore/blob/develop/docs/guide/playback.md) · [Streaming to a TV](https://github.com/onassau/StreamCore/blob/develop/docs/features/stream-to-tv.md)
