# Ratings

<img src="../images/showcase/ratings.webp" alt="The score you trust, on top. A film with its score, and the order of the sources." width="100%">

You trust one score more than another. Put that source on top, and see one number.

![The add-on reports the scores of two sources; the source at the top of your list decides which one you see](../diagrams/ratings.svg)

## Choose which score counts

An add-on can offer more than one source of ratings. Under Settings → **Metadata, trailers and processes** → **Get metadata** → **Ratings** you put them in order with the arrows, like the trailer sources.

- The first source with a score for the title counts. The next one fills the gap.
- Score and number of votes always come from the same source. They are never mixed or averaged. The name of the source is next to them.
- A new source goes above the one that also delivers the texts, until you choose an order yourself.
- The order counts on details, cards, filters and in **For you**. Lists of an add-on, such as "Top rated", keep the score and order of their own source.
- With one source there is nothing to order, and the settings say so.

Posters, texts, people and trailers do not change: only the score does.

## One number, not two after each other

Texts and scores come from different places, so a new title can arrive before its preferred score. Since v0.8.20 a card then shows **★ …** in the place of the score, until that source has answered. If it has no score, the next source counts. The placeholder only appears when an answer can be expected: the source is on, has scores, and knows this kind of identifier. When the add-on is away, fails twice or takes longer than 12 seconds, the known score is shown. Filters and suggestions do not wait and use what is known.

## With paired devices

A film that you synchronize takes its known scores along, with the names and notices of the sources (owner decision, 27 December 2026: everything that was fetched may be shared between paired devices). The other device shows them too, also when it has no add-on or has the source switched off. A score that a device fetched itself is only replaced by a newer one. An older StreamCore ignores the scores and receives the rest as before.

## Limits

- It needs StreamCore v0.8.4 or later. Released on 31 December 2026 with v0.8.6 and StreamCore v0.9.3.
- Two sources: TMDB, and [IMDb](imdb-ratings.md) if you switch it on.

## Related

[Ratings from IMDb](imdb-ratings.md) · [Film information](film-information.md) · [Synchronizing with your devices](https://github.com/onassau/StreamCore-SyncedDevicesMesh/blob/develop/docs/features/synchronize.md)
