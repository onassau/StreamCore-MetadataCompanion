# Film series

<img src="../images/showcase/order.webp" alt="The whole story in the right order. A film series by release and by the timeline of the story." width="100%">

See the films of a series in the order they came out, or in the order of the story.

![Four films by release and the same four by the timeline of the story](../diagrams/tour/order.svg)

Since v0.5.0-alpha the Companion tells StreamCore which films form a series, and in which order the story takes place.

## Where the order comes from

- **Year of release**: from TMDB. A collection there holds films and dates, nothing more.
- **Timeline of the story**: TMDB has no field for this. Wikidata links a film to the previous and next one, but that is mostly the order of release. The Companion therefore carries its own list: [`film-series.txt`](../../app/src/main/resources/film-series.txt), 79 series and 450 films. It was compiled by hand from general knowledge and compared with published viewing guides for a part of the series. It is not an official source.

Guides disagree about some series. Those have a note, which the app shows next to the switch: among others Marvel after *Avengers: Endgame*, X-Men, James Bond, Star Trek, Saw, The Conjuring and Terminator.

## How it stays correct

- A TMDB collection is only used when it contains a film of the series.
- A film number is only accepted when the year is right, with one year of margin.
- A film that TMDB has and the list does not know is added at its year of release. It has no place in the timeline until the list is extended, and StreamCore says so.
- A series that could not be read in full is marked incomplete, so StreamCore tries again later.
- A film of a known series can also be in a smaller TMDB collection of its own. Since v0.8.5 StreamCore (from build 146) may ask for that one too. It is left out when it holds every film that the list knows of the series, because then it is the same series once more.
- One series can be spread over several TMDB collections. *The Hunger Games* is: the first four films are in one, the prequels in another. The list names both, so new parts of either are found.
- Series outside the list come from the TMDB collection of the film itself, without a timeline.

## Updates without a new app

Since v0.6.1-alpha the app fetches [`film-series.txt` from the `main` branch](https://raw.githubusercontent.com/onassau/StreamCore-MetadataCompanion/main/app/src/main/resources/film-series.txt), at most once a day and only while StreamCore asks for film series. The switch is under *Film series* on the dashboard and is on by default.

- Nothing is sent along. GitHub sees an IP address and the moment, as with any website.
- The file is refused as a whole when one rule is broken, when it is much shorter than the bundled list, or when its version is not higher. The bundled list then stays in use.
- StreamCore receives a mark per series and reads only the changed ones again, normally within a day.
- The file must be on `main` before apps can fetch it. Until then they use the bundled list.

## Finding new films: the weekly check

The workflow *Film series check* compares the known series with TMDB and opens a pull request with new films. The place in the timeline is a suggestion; a person decides and merges. It is off until you set this in the repository under *Settings → Secrets and variables → Actions*:

| Kind | Name | Value |
| --- | --- | --- |
| Variable | `FILM_SERIES_CHECK` | `weekly` or `monthly` |
| Secret | `TMDB_TOKEN` | your own API Read Access Token |

It can also be started by hand. A schedule only runs from the default branch. If Actions may not open pull requests in this repository, it opens an issue that names the branch. It does not look for series that are missing from the list.

## Extending the list

Raise `# version` with every change; the weekly check does this itself.

Each series starts with `= key | title | TMDB collections | note`. The films follow in the order of the story: `number year label | title`. The label is optional and says when the film takes place. Keep the key: StreamCore stores the series under it. The unit tests check numbers, years, duplicates and limits.

## Origin

Film numbers were compared with Wikidata (CC0) and MovieLens identifiers. A few recent films could not be compared there; the check on the year covers those while the app runs. Collection numbers were compared with the default files of Kometa (MIT). Titles in the app always come from TMDB in the chosen language.
