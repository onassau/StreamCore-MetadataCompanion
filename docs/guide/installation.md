# Installing and connecting the Companion

<img src="../images/showcase/start.webp" alt="Pair once, enjoy every evening. The welcome page of the Companion, and the dashboard that shows what is ready." width="100%">

Install it next to StreamCore, confirm once, and your catalog fills with posters and stories. You need no key to look around: the demo works at once.

![Install next to StreamCore, confirm once who is asking, use your own key or the demo.](../diagrams/tour/start.svg)

## Before you begin

- A phone or tablet with Android 10 or later, with [StreamCore](https://github.com/onassau/StreamCore/blob/develop/docs/guide/installation.md).
- For your own films: a free account at [TMDB](https://www.themoviedb.org/signup), the public film database that the information comes from.
- The demo, trailers and one of the subtitle sources need no key.

## Installing

1. Open [Metadata Companion v0.8.7](https://github.com/onassau/StreamCore-MetadataCompanion/releases/tag/v0.8.7) and download the app under **Assets**.
2. Open the file. If Android asks, allow your browser or file manager to install apps.
3. Open StreamCore. The tour of the first start offers the add-on. Later you find it under **Settings > Add-ons > Metadata**.
4. Select the Companion and start pairing. The Companion shows which app asks for access. Check that it is StreamCore, and allow it.

You are done when StreamCore says that the add-on is connected. You can do this before or after adding a source. Pairing sends nothing about your account or your films.

## Adding your key

1. In your TMDB account, open [the API settings](https://www.themoviedb.org/settings/api) and create a free **API Read Access Token**. That long line of characters is your key.
2. In the Companion, open **Connections & API token** and select **Add token**. Paste the key.
3. Download the official logo as a PNG from [TMDB logos and attribution](https://www.themoviedb.org/about/logos-attribution), at most 512 KiB. Select **Import approved PNG logo**.
4. Read the [terms](https://developer.themoviedb.org/docs/faq) and confirm that your use fits them.
5. Select **Test connection**.

You are done when the Companion says **Connection verified.**

> Treat the key like a password. Do not put it in a chat, a screenshot or a report. The Companion keeps it encrypted on your device and never gives it to StreamCore.

**Why the logo?** TMDB asks every app to show where the information comes from. The logo is not part of the app, so you add the approved one yourself. Until then your own films are not looked up.

## Letting it work by itself

In StreamCore, open **Settings > Metadata, trailers and processes > Get metadata** and choose whether it may look up the films on your screen, and the film that you open. Hold still for a moment while scrolling: the titles in view go first.

Trailers have a permission of their own, under **Settings > Add-ons > Trailers**. [Trailers](../features/trailers.md)

## Disconnecting

Take the access back in the Companion, under **Paired applications**, or remove the key under **Connections & API token**. What StreamCore already saved stays in StreamCore until you clear it there. Without the Companion you keep the pictures of your provider, and everything still plays.

## Test builds

The development version has the newest functions first, and faults too. It is not a release.

- It installs next to the stable app, as **Metadata Companion Test**, and starts empty. Add your own key and logo there, and choose it in StreamCore under **Add-ons**.
- Sign in at GitHub, open the newest successful run from the table below, and download the app under **Artifacts**.
- A newer test build installs over an older one and keeps its data. A test build from before 28 December 2026 has a temporary signature and has to be removed once.
- Removing an app also deletes what it kept.

![Tested, then signed after approval by the owner, then an update for your installed app.](../diagrams/tour/versions.svg)

## All apps and versions

<!-- versions -->
| App | Signed release | Development version | Test build |
| --- | --- | --- | --- |
| [StreamCore](https://github.com/onassau/StreamCore/tree/develop) | [v0.9.4 (build 178)](https://github.com/onassau/StreamCore/releases/tag/v0.9.4) | [see its develop branch](https://github.com/onassau/StreamCore/tree/develop#readme) | [latest from develop](https://github.com/onassau/StreamCore/actions/workflows/android.yml?query=branch%3Adevelop+is%3Asuccess) |
| [Metadata Companion](https://github.com/onassau/StreamCore-MetadataCompanion/tree/develop) | [v0.8.7 (build 29)](https://github.com/onassau/StreamCore-MetadataCompanion/releases/tag/v0.8.7) | **v0.8.7 (build 29)** | [latest from develop](https://github.com/onassau/StreamCore-MetadataCompanion/actions/workflows/android.yml?query=branch%3Adevelop+is%3Asuccess) |
| [Synced Devices Mesh](https://github.com/onassau/StreamCore-SyncedDevicesMesh/tree/develop) | [v0.8.2 (build 25)](https://github.com/onassau/StreamCore-SyncedDevicesMesh/releases/tag/v0.8.2) | [see its develop branch](https://github.com/onassau/StreamCore-SyncedDevicesMesh/tree/develop#readme) | [latest from develop](https://github.com/onassau/StreamCore-SyncedDevicesMesh/actions/workflows/android.yml?query=branch%3Adevelop+is%3Asuccess) |
| [Offline Travel Cinema](https://github.com/onassau/StreamCore-OfflineTravelCinema/tree/develop) | [v0.1.0 (build 2)](https://github.com/onassau/StreamCore-OfflineTravelCinema/releases/tag/v0.1.0) | [see its develop branch](https://github.com/onassau/StreamCore-OfflineTravelCinema/tree/develop#readme) | [latest from develop](https://github.com/onassau/StreamCore-OfflineTravelCinema/actions/workflows/android.yml?query=branch%3Adevelop+is%3Asuccess) |
<!-- /versions -->

Made for StreamCore v0.9.3 and later. Versions v0.8.0 and v0.8.1 work too, without scores from IMDb, photos of the cast and extra subtitles. Older versions miss more: film series need v0.7.8, seasons v0.7.1, lists v0.7.0 and trailers v0.6.15. [Which versions work together](https://github.com/onassau/StreamCore/blob/develop/docs/compatibility.md)

The update from v0.8.6 to v0.8.7 was tested on an emulator. The release itself still has to be confirmed on a physical phone.

## Related

[All settings](settings.md) · [Privacy](privacy.md) · [Troubleshooting](troubleshooting.md)
