# Writers and anniversaries

<img src="../images/showcase/books.webp" alt="From book to film. A list of writers, and the films and series based on the work of one of them." width="100%">

Pick a writer and see every film and series from the books. Or see what came out on this very day, years ago.

![A writer and a shelf of books, and the films and series that came from them](../diagrams/tour/books.svg)

![A calendar page of 26 December points to films of 2016, 2001 and 1976](../diagrams/tour/birthday.svg)

Two list sources since v0.8.0. StreamCore shows them under *Discover lists*, like every other source; it knows nothing about them in advance.

## From book to film

- The choice of 40 writers is in [`writers.txt`](../../app/src/main/resources/writers.txt): a TMDB person number and a name, compared with Wikidata (P4985, CC0). Opening the choice asks nothing over the internet.
- Searching finds any other person that TMDB knows as a writer.
- The titles come from TMDB when you open a writer. A film or series counts when the writer is credited for a novel, book, short story, original story, play, comic, or as author or for the characters. A script that someone wrote for a film does not count.
- What most people rated comes first, with at most 200 titles.
- TMDB is filled in by volunteers, so a film can be missing. The credit "Story" is left out: it covers both adaptations and ideas made for a film.

## Anniversaries today

- Films whose first release was exactly 10, 25 or 50 years before today, on the clock of your device. One list with all three, and one for each.
- Only films with at least five votes. The combined list has the 20 best known of each year.
- Films of 29 February are shown on 28 February in a year without that day.
- The text names the date. A list that you saved in StreamCore changes when StreamCore refreshes it, daily by default.
- TMDB decides the date. It is the first known release, which can be a premiere.

Only the number of the writer, your search text or the dates go to TMDB, with your own token. In the demo everything stays on the device.

## Related

[Lists](lists.md) · [Discover and swipe in StreamCore](https://github.com/onassau/StreamCore/blob/develop/docs/features/discover.md) · [Rights and attribution](../development/attribution.md)
