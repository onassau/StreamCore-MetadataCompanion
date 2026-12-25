# Film series

Since v0.5.0-alpha the Companion tells StreamCore which films form a series, and in which order the story takes place.

## Where the order comes from

- **Year of release**: from TMDB. A collection there holds films and dates, nothing more.
- **Timeline of the story**: TMDB has no field for this. Wikidata links a film to the previous and next one, but that is mostly the order of release. The Companion therefore carries its own list: [`film-series.txt`](../app/src/main/resources/film-series.txt), 79 series and 449 films. It was compiled by hand from general knowledge and compared with published viewing guides for a part of the series. It is not an official source.

Guides disagree about some series. Those have a note, which the app shows next to the switch: among others Marvel after *Avengers: Endgame*, X-Men, James Bond, Star Trek, Saw, The Conjuring and Terminator.

## How it stays correct

- A TMDB collection is only used when it contains a film of the series.
- A film number is only accepted when the year is right, with one year of margin.
- A film that TMDB has and the list does not know is added at its year of release. It has no place in the timeline until the list is extended, and StreamCore says so.
- A series that could not be read in full is marked incomplete, so StreamCore tries again later.
- Series outside the list come from the TMDB collection of the film itself, without a timeline.

## Extending the list

Each series starts with `= key | title | TMDB collections | note`. The films follow in the order of the story: `number year label | title`. The label is optional and says when the film takes place. Keep the key: StreamCore stores the series under it. The unit tests check numbers, years, duplicates and limits.

## Origin

Film numbers were compared with Wikidata (CC0) and MovieLens identifiers. A few recent films could not be compared there; the check on the year covers those while the app runs. Collection numbers were compared with the default files of Kometa (MIT). Titles in the app always come from TMDB in the chosen language.
