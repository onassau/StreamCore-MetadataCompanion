# Film information

<img src="../images/showcase/film.webp" alt="Works alone, shines together. The same film in StreamCore without and with the Metadata Companion." width="100%">

Your provider sends little more than a name. The Companion finds the film behind it and brings the poster, the story, the score and the people who made it.

![Left the file name from a provider. Right the same film with poster, year, rating, cast and story.](../diagrams/tour/film.svg)

## What you get

- Poster, background picture, story, genres, running time, year and classification.
- [A score](ratings.md), [cast and crew](cast-and-crew.md), and the [film series](film-series.md) the film belongs to.
- [Trailers](trailers.md) and [the seasons](calendar.md) of a series.
- Related titles, with what you already have first.

You see it in the details of a film, on its card, in filters and in **For you**.

## Letting it work by itself

1. In StreamCore, open **Settings > Metadata, trailers and processes > Get metadata**.
2. Switch on looking up for the titles in view, for the title you open, or both.

The titles on your screen go first, up to twelve at a time and one question after the other. Scroll on, and the newer ones take over. What was found stays on your device: it is refreshed after a week at the earliest, and removed after 150 days without a refresh. Your own choice always stays.

## Recognising the same film

Providers write one film in many ways: with a year or without, in another language, with labels such as 4K. StreamCore cleans up the name, and the Companion compares it with the names under which the film is known.

| What it finds | What happens |
| --- | --- |
| One title that certainly fits | It is used |
| Several that could fit | You see the candidates and choose. StreamCore remembers it |
| The posters are the same too, and you allow comparing them | That counts as extra evidence. [When posters count](https://github.com/onassau/StreamCore/blob/develop/docs/technical/automatic-poster-matching.md) |
| Nothing certain | The film keeps its own name and picture, and is tried again after a week |

Versions of the same film come together on one card, also when their names are in different languages. [How bundles work](https://github.com/onassau/StreamCore/blob/develop/docs/features/bundles.md)

## Correcting a mistake

Open the details, select the pencil, and choose the right title or say that it is another film. Your choice always wins from what is found automatically.

## Limits

- It needs [your own free key](../guide/installation.md#adding-your-key), except for the demo.
- What the film database does not know, or has wrong, the Companion cannot tell either. Volunteers fill it.
- Not tested yet: a complete catalog with the live service on a physical phone, in the released version.

## Related

[Ratings](ratings.md) · [All settings](../guide/settings.md) · [Privacy](../guide/privacy.md) · [The connection with StreamCore](../technical/headless-ipc.md) · [Browsing in StreamCore](https://github.com/onassau/StreamCore/blob/develop/docs/guide/catalog.md)
