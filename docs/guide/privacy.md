# Privacy

<img src="../images/showcase/privacy.webp" alt="You decide what it may look up. One setup page with a switch per source, and the page for your own token." width="100%">

The Companion never hears which streams you have, never sees your password and does not know what you watched. It only gets a title to look up.

![StreamCore asks with a title, the Companion asks the service, and stream addresses, passwords and history stay home.](../diagrams/tour/privacy.svg)

## What StreamCore gives the Companion

The title, whether it is a film or a series, the year, the language, and the number of a title that was already found. For subtitles also the season and episode. **Never** a stream address, an account, a password or your viewing history.

## What each source gets to see

Every source sees your IP address when the app asks it something, as every website does.

| Source | When | What it learns |
| --- | --- | --- |
| TMDB, film information | After you added your key | Title, kind, year, language, your own key. Pictures come from its picture server |
| IMDb, ratings | Off until you switch it on | That you fetch one file with all scores, at most once a day, or once a week over mobile data. Never a title |
| GitHub, timelines of film series | On; one switch turns it off | That a public text file is fetched, at most once a day |
| Trailer sources | Off until you switch one on | That its public list is fetched, and which trailer you play. Not what you searched for |
| Wikidata | Only with YouTube trailers on | That an app reads one public line, once a month |
| YouTube | Only after a tap on a trailer | What its own app or website collects. That is outside our apps, with its own ads and tracking |
| Subtitle sources | Off until you switch one on | The title, season and episode, and the languages |

External services have their own terms and privacy rules.

## Hiding your address

For trailers you can use a SOCKS proxy, for example Tor through Orbot: **Trailer sources > Hide IP address**. A source then sees the address of the proxy. Is the proxy away? Then there is no connection, and never a direct one instead. It does not cover film information, subtitles or YouTube.

## What stays on your device

- Your key, and the keys and logins of subtitle sources, are encrypted (AES-256-GCM, with the Android Keystore).
- There is no telemetry, no advertising and no account of ours.
- The apps are left out of Android backups.
- You can take back every permission: **Paired applications** in the Companion.

## Related

[What a subtitle source learns](../features/subtitle-sources.md#what-a-source-learns) · [Who sees what with trailers](../features/trailers.md#who-sees-what) · [Privacy of StreamCore](https://github.com/onassau/StreamCore/blob/develop/docs/guide/privacy.md) · [Reporting a weakness](../../SECURITY.md)
