# Troubleshooting

Look for the symptom. The dashboard of the Companion shows at a glance what is ready and what is missing.

## Connecting

### StreamCore does not find the Companion

**Cause.** It is not installed, or you use a test build of one app with a release of the other and chose the wrong one.

**Solution.** Open the Companion once, then **Settings > Add-ons > Metadata** in StreamCore. A test build is listed as **Metadata Companion Test**.

### Access is refused after an update

**Cause.** The app has another signature than before, for example a test build in the place of a release.

**Solution.** Check that the app comes from [the official page](https://github.com/onassau/StreamCore-MetadataCompanion/releases) and pair again.

### "Token or access rejected."

**Cause.** The key is incomplete, or it is the short API key and not the long **API Read Access Token**.

**Solution.** Copy the long one from [your TMDB settings](https://www.themoviedb.org/settings/api), select **Replace token**, and then **Test connection**.

### "Complete logo and terms review first"

**Solution.** Import the official logo and confirm the terms. [Adding your key](installation.md#adding-your-key)

## Film information

### Films stay without a poster or a story

**Cause.** Looking up by itself is off, there is no key, or only demo titles are recognised.

**Solution.** Check the dashboard, then **Settings > Metadata, trailers and processes > Get metadata** in StreamCore. Hold still while scrolling. Open a film to give it priority.

### A film has the wrong information

**Solution.** Open the details, select the pencil and choose the right title. StreamCore remembers it. [How a film is recognised](../features/film-information.md)

### "Search results expired" after I choose a title

**Cause.** Up to v0.8.6 the Companion kept one set of results. A film that was looked up in the background took the place of yours.

**Solution.** Update the Companion to v0.8.7 or StreamCore to v0.9.4. Until then, select **Try again** and choose once more.

### It goes slowly

**Cause.** The Companion is careful with the service: at most 240 questions a minute, and slower at once when the service asks.

**Solution.** Leave StreamCore open. **Activity & diagnostics** shows whether the service asked to wait.

### There is no score from IMDb

**Cause.** The scores were not fetched yet, or TMDB does not know the IMDb number of that title.

**Solution.** Open **Ratings** and select **Fetch now**. Without a number the score of TMDB stays. [Ratings from IMDb](../features/imdb-ratings.md)

## Trailers and subtitles

### There is no trailer

**Cause.** No source is on, trailers are not paired, or no source has it. In our own sample three out of four titles had one.

**Solution.** Check **Trailer sources** and **Settings > Add-ons > Trailers**. With a proxy: is it running?

### A trailer opens another app

**Cause.** That trailer is on YouTube. Our apps do not play those themselves.

**Solution.** Switch YouTube off under **Trailer sources** if you do not want it. [YouTube](../features/trailers.md#youtube)

### No subtitles are found

**Cause.** No source is on, a key is missing, or the daily limit is reached.

**Solution.** Open **Subtitle sources** and select **Test source**. It also shows what is left today, when the service tells it. [Subtitle sources](../features/subtitle-sources.md)

### The subtitles run early or late

**Cause.** They were made for another cut of the film.

**Solution.** Move them in steps of half a second in the player, or choose other ones from the list.

## Reporting a problem

Open an [issue](https://github.com/onassau/StreamCore-MetadataCompanion/issues) with the versions of both apps, your device, the steps, and what you expected. Leave out your key, your account and the name of your provider.
