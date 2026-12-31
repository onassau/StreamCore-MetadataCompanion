# IMDb ratings

*Development version (v0.8.2, build 23), with StreamCore v0.8.4 (build 120).*

<img src="images/showcase/film.webp" alt="Works alone, shines together. The same film in StreamCore without and with the Metadata Companion." width="100%">

A file name says nothing about quality. A score and its votes do, from the source that you trust.

![Left the file name from a provider. Right the same film with poster, year, rating, cast and story.](diagrams/tour/film.svg)

IMDb often has more votes than TMDB. Switch it on during setup or on the overview under **Beoordelingen**. It is off by default. In StreamCore you then choose which source comes first; [how that works](https://github.com/onassau/StreamCore/blob/develop/docs/ratings-and-retention.md).

- **Only the score and the number of votes** come from IMDb. Posters, texts, people, trailers and lists stay with TMDB.
- **One file for everything.** The app fetches the daily ratings file from the [IMDb Non-Commercial Datasets](https://data.imdb.com/non-commercial-datasets), at most once a day and once a week over mobile data. IMDb sees your IP address, never which titles you have.
- **Exact titles only.** The link is the IMDb ID that TMDB delivers with a film or series. Without that ID the TMDB score stays.
- **Kept small.** The scores are stored as a sorted table of 8 bytes per title in the private storage of the app, outside backups. Switching off deletes it, and StreamCore removes what it fetched from it.
- **A failure costs nothing.** The previous file stays in use, and the app tries again after an hour. An incomplete or damaged file is never used.
- The website of IMDb is not read.

Information courtesy of IMDb (https://www.imdb.com). Used with permission. For personal, non-commercial use. [Terms and choices](https://github.com/onassau/StreamCore/blob/develop/docs/metadata-speed-and-people.md#terms-of-imdb-and-tmdb-checked-27-december-2026).

The real download was not part of the automated tests; those use an invented file. The demo has an invented second source, *Demo Publiek*, to try the order without internet.
