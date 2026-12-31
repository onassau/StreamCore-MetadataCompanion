# Film series and collections

<img src="../images/showcase/order.webp" alt="The whole story in the right order. A film series by release and by the timeline of the story." width="100%">

Winter came out first, but the story starts in spring. Switch the order and see which film you still miss.

![Four films by release and the same four by the timeline of the story](../diagrams/tour/order.svg)

A film series is a set of films with an order. A collection is how the app shows one series, with your progress. There is no second film: every card leads to the same bundle, with the same watch state.

## What you get

- **Film details**: the films of the series in a row, the place of this film ("Part 3 of 8"), and a switch between **By year**, **Timeline** and **My order**. The first two are one choice per profile; the own order belongs to one series.
- **A film that is missing**: dimmed, with a magnifying glass. A tap opens the regular catalog search with the title filled in, on top of the current page. Back returns to that page. The information icon shows what is known about the film, including the watchlist.
- **A film that is still to come**: dimmed, with an information icon. A tap opens [its own page](#a-film-that-is-still-to-come).
- **Collections** in the film catalog, in the channel and genre display: series of which at least one film is available. Move or hide it in **Manage categories**.
- **Collection page**: seen and available films, average score, years, running time, time left, and the next film that can be played in the chosen order.
- **See all**: all collections, with search, order and filters.

## A film in several collections

Some films belong to more than one collection: a prequel is a part of the whole story, and also of a smaller collection of prequels. Since v0.9.2 the film details show all of them.

- The best known collection is on top. The others are below it, closed, under **More collections (n)**.
- Best known means the most votes of all its films together. With equal votes the collection with more films goes first, then the order of the extension. A number that arrives while the page is open does not move the collections; the next time you open the page counts.
- A smaller collection that only repeats a known series is left out.
- The well-known series come from the list of the extension. The film's own collection is asked separately, only for the film that you open, and at most once per 30 days. This needs an extension that offers it, such as Metadata Companion v0.8.5 (build 26); with an older one the known series stay as they were.

## Your own films in a collection

The three dots next to the order open **Change films and order**, one screen for both:

| Action | What it does |
| --- | --- |
| **Add a film** | Offers the films of related collections first, and a search through the extension |
| ✕ next to a film | Leaves the film out. It moves to **Left out of this series**, with **Put back** |
| Drag, or the arrows | Makes **My order** |
| **Put the original films back** | Undoes everything that you added or left out; your order stays |

- Added and left out films count in every order, for progress, and on the collection page. In the order of release an added film gets the place of its year. In the timeline it stands with the films without a known place.
- Everything is saved at once, per profile, on this device. An update of the series never changes it. You can also [share it](#share-your-changes).
- One film always stays, so a collection can not disappear by accident.

## Share your changes

**Share changes** is a switch in the same three dots, and in **Preferences > Film series**. It is off until a profile switches it on, and counts for all series at once.

| Situation | What happens |
| --- | --- |
| You switch it on | Everyone who shares sees and edits the same films and the same **My order**: other profiles on this device and, with Synced Devices Mesh, on your linked devices |
| Your profile never chose, and somebody shared a change | The collection asks once: **Changed on Tablet**, with **Accept** or **Not now**. Nothing changes without a tap |
| Two people change the same series | The newest change counts, for the whole series |
| You already had changes yourself | They go along. Where a series was shared before you joined, the shared version counts |
| **Put the original films back** | Counts for everyone who shares |
| You switch it off | You keep what you see now, for yourself. The others go on |

- Which order is on the screen stays a choice of each profile.
- A device that is off or away hears the newest state later, when StreamCore is open on both.
- On another device the film series arrives through a film of that series that both devices know from the same source. Without such a film it waits.
- Films travel as an identifier with title and year. No address, account, profile name or watch state goes along; the name of the device does.

## A film that may be in your catalog

A source often names a film without a year. The title then fits, but does not prove which film it is, so the card says **Possibly available**. Since v0.8.15 these films are looked up without opening them:

1. The page of a series asks about every possible film, one at a time: first one version of each film, then the other versions. The film that is being asked shows **Checking…**.
2. The answer goes through the regular lookup of a card: the title when it is unique, otherwise the poster if you allow that. Only a certain match is stored.
3. The film becomes available at once and its other versions join it. A title that proves to be another film no longer counts for the series.

| Situation | Result |
| --- | --- |
| No certain match | The film stays possible. It is asked again after an hour or a restart of the app, or after a day when the extension knows no such title |
| Automatic metadata is off | Nothing is asked |
| A film that you rejected yourself | Never asked |
| The extension asks to wait | The page stops asking |

The page that is open goes first, then the row under an opened film, then all other series in the background when background processes are on. At most eight versions per film are asked. A version that already got its metadata from another version costs no request.

## A film that is still to come

Since v0.8.2 every title that is not found and has a release date in the future opens a page about its trailer and facts, from a film series, a list, a rail or the watchlist.

| Part | Loading | Known | Not known |
| --- | --- | --- | --- |
| Trailer, always the same size | Looking for a trailer… | The best trailer, large, with a play button; other videos below | No trailer available yet, trailers are off, or not available now |
| Release | | Date and days to go | |
| Summary | Grey lines | Text | No summary yet |
| Date, genres, running time, language, classification, director, cast | Grey bar | Value | Not known yet; not available when the Companion did not answer |

- Streams and streaming services are left out. A possible match at a source is still listed.
- The series or list already identifies the title, so the details take one request without a search, at the priority of an open details page. The answer stays in memory for an hour and is never linked to the catalog.
- With automatic metadata off nothing is requested; what the list knows stays visible.
- Trailers follow the existing trailer settings and consent in the extension.

## Own order and suggestions

**My order** starts from the order on screen. Drag a film by its handle or use the arrows. Every change is saved at once, per profile, on this device. Fetched data never writes there. A film that appears later gets the place of its release until you move it.

A film without a place in the timeline leads to one suggestion at a time on the collection page: after the film that was released before it. **Accept** saves that as your own order, **Place it myself** opens the editor as well, **Ignore** hides it for good. A film that joins a series with an own order gets the same question.

| Setting (**Settings > Preferences > Film series**) | Choices | Default |
| --- | --- | --- |
| Default order | By year, Timeline | By year |
| Suggest a place for new films | on, off | on |
| Check for new films (owner of the device) | Off, Weekly, Monthly | Weekly |

Checking happens while the app is open. **Off** leaves known complete series as they are; a series that you meet for the first time is still read. The list of series is read from the extension once a day, or once a month with **Monthly**. The settings file exports these three choices but not the own orders, because those hold references of this device.

## Limits

- It started in StreamCore v0.7.10 with Companion v0.6.1-alpha, and is part of the signed release v0.8.0. Later additions name their version above.
- Automated checks use invented series. A real catalog with the live service on a physical phone still has to be confirmed.
- The timelines are a list of our own: 79 series. Guides disagree about some of them. [Where the order comes from](../technical/film-series.md)

## Related

[Lists](lists.md) · [Film information](film-information.md) · [Sharing with your devices](https://github.com/onassau/StreamCore-SyncedDevicesMesh/blob/develop/docs/features/share-film-series.md) · [How StreamCore keeps collections](https://github.com/onassau/StreamCore/blob/develop/docs/technical/film-series.md)
