# Demo-data · Metadata Companion

The metadata half of the StreamCore demo, versioned with the code. The app reads `metadata.json`, `posters/`, `backdrops/`, `people/` and `video/` from its own APK. No token, no account and no internet connection is involved.

Switch it on in the Companion with **Demo gebruiken**, and switch on the [demo provider of StreamCore](https://github.com/onassau/StreamCore/tree/develop/Demo-data). Each half works alone. Together they show the separation: Core knows streams, this app knows what the titles are about, and the two only meet through the ordinary add-on connection.

With your own API token as well, demo titles come from here and all other titles from TMDB. Demo titles are never sent to TMDB or to a trailer source.

| Path | What it is |
| --- | --- |
| `metadata.json` | Films, series with episodes and dates, people, genres, services, film series and lists |
| `posters/`, `backdrops/` | Artwork, 500×750 and 960×540 |
| `people/` | Portraits of the invented cast and crew, 400×600 |
| `video/` | The trailer that every demo title gets: Big Buck Bunny |

## Format

- `schema` is the format; the app refuses a format it does not know. Raise `version` when the content changes.
- Demo identifiers have ten digits and start with `99`. That range keeps them apart from TMDB. They never change meaning.
- Texts are `{nl, en}`. `aliases` are other titles under which a film is found.
- `collections[].story` is the order in which the story takes place; the release order follows from `released`. An optional `label` names the moment.
- A collection with `own` is not among the well-known series. It is found through its films, so *De Wachter van Kaap Noord* shows two collections.
- A season has `firstAired` with `everyDays`, or `weekly`, which places it around the current week. The demo provider uses the same rule.
- An announced film has no rating, votes or runtime.
- `audience` is an optional second score with votes, from the invented source *Demo Publiek*. It shows the order of rating sources in StreamCore. A title without it keeps its own rating.
- A film with `birthday` keeps its year and came out on today's date, so *Vandaag jarig* always has something to show (Neonrivier and The Lattice in 2026).
- A crew job such as `Novel` marks a writer; those people appear under *Van boek naar film* (Elsa Brandwacht, Cornelis Inktpot).
- `people[].photo` names a portrait in `people/`. Four people have none, to show what the app does then. Mira Valkenhorst both plays in *Asfaltkoning* and wrote it, so that film appears once in her work with two roles.

For a new feature, add an optional field and a title that shows it. `DemoMetadataTest` looks up every title and opens every film series, list and picture through the normal client.

The pictures come from the generators in the Demo-data folder of StreamCore: `tools/artwork.mjs` and, for the portraits, `tools/portraits.mjs`.

## Rights

- Titles, people, services, ratings and descriptions are fictional. Nothing here comes from TMDB. The artwork is part of this repository and has its licence.
- The trailer is taken from **Big Buck Bunny**, © 2008 Blender Foundation, [www.bigbuckbunny.org](https://www.bigbuckbunny.org), licensed under [Creative Commons Attribution 3.0](https://creativecommons.org/licenses/by/3.0/), shortened and re-encoded.
