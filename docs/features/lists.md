# Lists

<img src="../images/showcase/lists.webp" alt="What shall we watch tonight? Lists and collections, and films with an anniversary today." width="100%">

Popular, new or out on this very day: every list is compared with your own catalog, so you see at once what you can play.

![Pick a list, your device compares it, and you see what you have.](../diagrams/tour/lists.svg)

An external list is a way of looking at the library you already have. It is never imported as media. A film that is in ten lists and at three providers stays one bundle with one card, one detail screen and one watch state.

![From sources to one experience](../diagrams/external-collections.svg)

## Adding a list

1. In StreamCore, select the compass icon.
2. Open **Discover lists** and choose a source: popular, new, upcoming, top rated, by genre, period or streaming service, [writers](books-and-anniversaries.md), [anniversaries](books-and-anniversaries.md), or a public list by its address.
3. Look at the list first, or add it. It then stands as a row between your films.

You are done when the row shows in **Movies** or **Series**. **Manage categories** moves or hides it.

## What you get

- **Discovery** (compass icon): own collections, list browser, swipe, and the part of the watchlist that is not in the catalog yet.
- **List browser**: the sources that the extension offers, with their own search, address or number, and filters. A list can be viewed before it is added.
- **Rails**: collections stand between provider channels and genres. **Manage categories** orders, hides and edits all of them in one place, for films and series and per display mode.
- **Collection editor**: combines external lists, channels, genres, provider categories, watchlist and favorites. Availability filter, order, hide watched films, refresh interval, visibility.
- **Completeness** (v0.7.1): a series shows how many released episodes are available, what is missing per season, and which other source has it.
- **Release calendar** (v0.7.1): films and episodes from the watchlist, own lists and followed series, as a list or a month.
- **For you** (v0.7.2): suggestions from the own catalog, each with its reason. Also a rail, a swipe pile and a source in the editor.
- **Swipe**: every rail or combination of rails can be the pile, films or whole series, for one person, for several people who take turns on one device, or for people who each use their own device ([v0.7.4](https://github.com/onassau/StreamCore-SyncedDevicesMesh/blob/develop/docs/features/swipe-together.md)). The page asks only what, who and start. All other choices are on **Settings > Preferences > Swipe**, which the gear opens directly; going back continues the same pile.
- **Swipe card** (v0.7.3): title, year, length, seasons, classification, genres, rating, summary and people, from saved metadata. A slider that is always visible sets trailers to play or pause. Trailers start after a card has rested for 0.7 seconds, without sound by default, from a trailer you linked or the chosen extension. The pile uses one player, which stops with the card.

## What the labels mean

| Label | Meaning |
| --- | --- |
| **Available** | A confirmed version is in the active catalog and opens like any other title |
| **Possibly available** | Something resembles it. Never played or counted as available before the user confirms |
| **Not available** | Not found at the enabled sources |
| **Coming soon** | Not found, and the release date is in the future. Its page leads with [the trailer and the facts](film-series.md#a-film-that-is-still-to-come) |
| **Removed** | Was available before; the sources no longer offer it |

A title that is available but falls outside the current catalog filters is left out of that view. It is not called unavailable.

## Limits

- Lists come from TMDB, so they need [your free key](../guide/installation.md#adding-your-key), except in the demo.
- Released in v0.8.0. Automated checks use invented lists; a real list service with a real catalog on a physical phone still has to be confirmed.

## Related

[Discover and swipe in StreamCore](https://github.com/onassau/StreamCore/blob/develop/docs/features/discover.md) · [Writers and anniversaries](books-and-anniversaries.md) · [The release calendar](calendar.md) · [How it works inside](https://github.com/onassau/StreamCore/blob/develop/docs/technical/external-discovery-collections.md)
