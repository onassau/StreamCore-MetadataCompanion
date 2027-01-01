# Cast and crew

<img src="../images/showcase/cast.webp" alt="Where do I know them from? The cast of a film, and everything of one person." width="100%">

You recognise a face and wonder where from. Tap it for all their films and series, with a count of what you already have.

![Tap a face, see all the work, and how much of it you have.](../diagrams/tour/cast.svg)

![Names, roles and photo paths come with the details of a title; one request per person gives all films and series; your phone counts them against your own catalog](../diagrams/cast-and-crew.svg)

The details of a film or series show the people who made it, with a round photo, their role and what you have of them. Tap somebody for all their films and series.

| The people in a film | Everything of one person |
| --- | --- |
| ![Row of people with a photo, a role and counts](../images/cast.webp) | ![Page of a person with a large photo, totals and posters](../images/person.webp) |

*Invented people and titles of the demo.*

## What the numbers mean

**🎞️ 3/16 🎬 6/7**: your catalog has 3 of the 16 films and 6 of the 7 series.

- **Every title counts once.** Somebody who played in a film and also directed it has one film. Cast and crew are counted together.
- **The first number is what you certainly have.** The rules are the same as for lists: your own decision, then an accepted match, then the same title and year. A title that is only possibly the same does not count. Several streams of one film are one film. Switched-off sources do not count.
- **The second number is everything that is out.** Titles that are still to come, or have no date, are on the page but not in the count.
- **Talk shows, news and a word of thanks are left out.** Being a guest is not a role, and would make the number of series meaningless.
- The numbers follow your catalog. They can grow while titles are still being recognized.

Leaving out talk shows, news and unreleased titles is a proposal of the project; the owner has not decided on it yet.

## The page of a person

First what is in your catalog, then what may be in it, then what is not, then what is still to come. The most popular titles come first, and you can choose films or series. A title that you have opens its normal details. Another title opens a page with its summary, trailers and its own cast, from where you can put it on the watchlist. Back returns to the person, and then to the title you came from.

From StreamCore v0.9.4 (in development) each part is a section. Tap its heading to close or open it, for example to put away what you already have. Everything is open when you come in, and what you close stays closed while you visit a title and come back. Titles in a closed section are still looked up.

What is still loading keeps its place. A dash means that the numbers are not available. Somebody without a photo gets initials.

## A title that may be in your catalog

A source often names a film without a year, or a year beside the one of the metadata. Then the name fits, but does not prove which film it is, and the card says **Possibly available**. Since v0.8.18:

- **The page looks them up itself**, one at a time and only while it is open: the same check as for [a film of a series](film-series.md#a-film-that-may-be-in-your-catalog). The title that is being checked shows **Checking…**. Only a certain match counts. It follows your setting for automatic metadata.
- **What stays possible, you decide.** Tap the title for its normal details. At the top stands the question whether it is the same title, with the reason why that is not certain.

| Your answer | What happens |
| --- | --- |
| **Yes, the same title** | It counts at once, also without internet. The information is fetched with the identity that is already known, without a search |
| **No, another title** | It no longer counts as this title. Information that was stored because it seemed the same is removed |
| Later another answer | The same place offers the opposite answer |

Does your source have more items with that name, then you can go to the next one from there. If the regular matching proves the title while you look, the question is replaced by **Recognised as** and the name.

## Limits

- It needs Companion v0.8.3 and StreamCore v0.8.5 or later. Released on 31 December 2026 with v0.8.6 and StreamCore v0.9.3. Possible titles are looked up from StreamCore v0.8.18.
- The film database is filled by volunteers: a photo, a role or a film can be missing.

## Related

[Film information](film-information.md) · [Speed, terms and people inside StreamCore](https://github.com/onassau/StreamCore/blob/develop/docs/technical/metadata-speed-and-people.md)
