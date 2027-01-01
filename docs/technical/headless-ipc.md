# Headless metadata protocol v2

Introduced in Core 0.5.5.2-alpha and companion 0.1.2-alpha. Current Core 0.5.12 and companion 0.1.3-alpha use v2 with the optional capabilities below. See [current boundaries and tests](https://github.com/onassau/StreamCore/blob/develop/docs/technical/architecture.md).

![Headless service and trust boundary](https://raw.githubusercontent.com/onassau/StreamCore/develop/docs/diagrams/headless-ipc.svg)

## Setup and identity

**Setup in one go (v0.7.0-alpha).** The setup intent may carry `nl.streamcore.extra.APP_LANGUAGE` (`nl` or `en`), `nl.streamcore.extra.ONBOARDING` and `nl.streamcore.extra.DEMO_CATALOG`. They are read only on the setup action with a caller that Android identifies. With `ONBOARDING`, one page shows the package and signer, and a single button authorizes metadata and trailers for that signer. With `DEMO_CATALOG`, the bundled demo is switched on when no token is configured; it sends nothing. No extra can switch on a source or give consent. List requests may carry `appLanguage`; names and explanations of lists follow it.

**Pace (v0.7.0-alpha).** The interval starts at 300 ms and never goes below it on its own; the rolling limit is 240 requests a minute. The service documents a limit of about 40 requests a second that may change. `429`, `Retry-After` and low remaining budgets keep priority.

Discover exported services via `nl.streamcore.action.METADATA_SERVICE`. The user explicitly selects a service component. Core pins the current SHA-256 signer set and checks its installed package, UID and component before binding and requests. No hardcoded external service package names in Core. A missing component or changed signer requires selection again. Core launches the unique explicit `nl.streamcore.action.METADATA_SETUP` Activity in that package only on user action, using an Activity result. The add-on obtains the calling package from Android (not Intent extras), displays its current signer fingerprint, and requires explicit authorization. It stores one authorized package and signer set. Each Messenger message checks Android's sendingUid against that package and signer, rejecting unauthorized calls before any network operation. Revocation is available in the add-on; resetting the selection in Core is separate from revocation. Independently signed APKs are supported. This is owner-authorized trust, not a claim that arbitrary installed apps are safe.

**Titles you can read (v0.8.6).** For a language without a translation the service sends the original title and poster, also in another script. Then the add-on asks once more in English: a search only when a result has no title in the language that was asked for, a title only when it was made in another language than that one or English. The answer holds the translated title, else the English one, else what the service has; the poster in the language of the user, else in English, else without text. Search results keep the poster that the service sent, because the host compares it with the one of the stream. The protocol did not change, so every StreamCore version benefits.

## Transport

An explicit bound service, not a persistent service, hidden Activity, exported Core service, or background scheduler. Android Messenger asynchronous messages: request `what` operation; primitive Bundle with version=2 and UUID id; reply Messenger. Response what=100, version=2, id, operation, status plus bounded operation-specific payload. Core verifies the sending UID, correlation ID, operation and version. Core binds only the selected component and verifies its current signer; errors/disconnect/timeout/cancellation release the binding. Service cancels active network calls when the client dies or unbinds; cancellation is best effort and late results are discarded. At most one active operation and one five-minute session (monotonic clock) per service instance. One session is scoped to the authorized UID and reply Binder; candidate handles are random UUIDs, not arbitrary external IDs. Starting a new search invalidates the previous session. *(Changed: from Companion build 29 that holds per reply Binder. Each client keeps its own session, at most 100 at a time, so a background lookup no longer ends the results somebody is choosing from. StreamCore from build 178 does not rely on it: after `expired` on DETAILS it repeats the same SEARCH, at most twice, and continues only when exactly one candidate has the same title, original title, kind, year and summary.)*

| what | Operation | Request fields | Response payload |
| --- | --- | --- | --- |
| 1 | STATUS / capabilities | none | capabilities string: search,details,artwork,cancel |
| 2 | SEARCH | title (1–200), kind MOVIE/SERIES, year (0 unknown), language | session UUID, candidates JSON |
| 3 | DETAILS | session UUID, handle UUID | handle, validated record fields, optional inline poster/backdrop |
| 4 | ARTWORK | session UUID, handle UUID | handle, optional bounded inline poster |
| 5 | CANCEL | target request UUID | acknowledgement |

Candidate JSON: maximum 20 items, 32 Ki characters. Each item includes opaque handle, title, optional originalTitle, kind, nullable year/rating/votes, overview max 240 characters. Details reuse existing bounded v1 record validation and optional descriptive extensions (no executable data or URL). Static images each max 96 KiB with dimension/type validation. Core validates candidate kind/year/title/alias before saving. Search summaries are sent before artwork; the ARTWORK operation is available for future prefetch. The original v2 selected detail fetch downloaded poster and backdrop serially in the add-on; text is returned even if an image fails. Parallel thumbnail prefetch, reuse and progressive detail rendering were follow-up work. See the prefetch and refresh section below. Service handles status strings ok, unpaired, setup_required, incompatible, invalid, busy, expired, rejected, rate_limit (retrySeconds), failed and cancelled. Limits: connect/status 5 s; search 25 s; selected details 45 s; artwork 18 s, all upper timeouts rather than performance targets. Rate limiting is currently scoped to the service instance and requires stronger retention across sessions in the next increment.

No source name/ID, playback URL, history, credentials or catalog dump crosses IPC. Service-specific adapters, account setup, branding and attribution stay in add-on. The currently authorized user's registration/terms configuration remains in effect; public distribution is not authorized by this change.

## Optional extras operations (Companion v0.1.8-alpha)

Operations 8–11 (`ExtrasWire`) have their own consent, queue and cancellation and do not need a metadata token. They never return a source link. Since v0.5.0-alpha a host that names `link.v1` in STATUS and SEARCH also receives results marked `external`, if the user enabled them; OPEN then returns an opaque, immutable PendingIntent in `link`. STATUS lists enabled sources only. For all other results OPEN grants the paired app read access to a temporary `content://` stream, withdrawn by RELEASE, disconnect or process death. [Contract and privacy](https://github.com/onassau/StreamCore/blob/develop/docs/technical/companion-trailers.md).

## Lists operations `lists.v1` (Companion v0.2.0-alpha)

Operations 12–21 (`ListsWire`) use the existing metadata pairing and token. They have their own bounded queue and cancellation, and share the request guard with metadata lookups.

| what | Operation | Request fields | Response payload |
| --- | --- | --- | --- |
| 12 | STATUS | language | `features` with `lists.v1`, `episodes.v1` and `series.v1`; sources with filters and attribution |
| 13 | BROWSE | source, query, options, language | at most 40 lists |
| 14 | GET | source, list, language | the current definition of one list |
| 15 | ITEMS | source, list, page, language | at most 100 titles per page, 50 pages |
| 16 | ARTWORK | up to 6 artwork keys, landscape, large | bounded images |
| 17 | CANCEL | target request UUID | none |
| 18 | SERVICES | kind, title identifier, language | names of streaming services and their attribution |
| 19 | EPISODES (`episodes.v1`, v0.3.0-alpha) | namespace, series identifier, language | `schedule`: ended, complete, seasons with number, release date and title per episode |
| 20 | SERIES (`series.v1`, v0.5.0-alpha) | list (series id) **or** namespace and externalId; language | `series`: films in order of release, story order, note, complete, attribution. Absent when the film is in no series. Since v0.8.5 with the optional boolean `own`: the collection that TMDB itself names for the film; absent when it adds nothing to the known series |
| 21 | SERIES_INDEX (`series.v1`, v0.5.0-alpha) | language | `index`: at most 200 series, best known first. Since v0.6.1-alpha also `revisions`: a mark per series that changes with its contents. Since v0.8.5 also `own`: this version answers `own` in operation 20 |
| 22 | STATUS of ratings (`ratings.v1`, v0.8.2) | none | `features` with `ratings.v1`; `sources` that are on, best first: id, label, notice, namespace of the identifier it knows, and a mark that changes with the scores |
| 23 | LOOKUP of ratings (`ratings.v1`, v0.8.2) | source, up to 200 identifiers | `scores`: identifier, rating and votes; an identifier without a score is left out |
| 24 | WORK of a person (`people.v1`, v0.8.3) | namespace, person reference, language | `work`: at most 300 films and series, best known first, each once with all roles; how many released ones are left out; attribution |
| 25 | STATUS of subtitles (`subtitles.v1`, v0.8.4) | none | `features` with `subtitles.v1`; `sources` that are on: id, label, notice, ready, and what is left for today when known |
| 26 | SEARCH for subtitles (`subtitles.v1`, v0.8.4) | `query`: up to 4 names, film or episode, year, season, episode, up to 4 languages, namespace and identifier | `result`: at most 80 offers with an opaque reference, language, release and marks, and the outcome per source |
| 27 | FETCH subtitles (`subtitles.v1`, v0.8.4) | reference | `text`: SRT or WebVTT as gzip, at most 512 KB packed and 2 MB of text |

### Subtitles (`subtitles.v1`, v0.8.4)

Needs only the pairing for metadata, no TMDB token. The outcome per source is `ok`, `none`, `failed`, `limit` or `account`, so a failure is never told as "nothing found". A reference is unknown to StreamCore and valid as long as the service runs. FETCH answers with the usual rate limit status when a source is used up, and never with an address. Subtitles have a queue of their own. [The sources](../features/subtitle-sources.md)

### People (`people.v1`, v0.8.3)

A credit in the `extended` answer of DETAILS has two optional extra fields: `person`, an opaque reference, and `photo`, an artwork key. An older StreamCore ignores them. STATUS (operation 1) names the capability `people`. ARTWORK (16) takes an optional `portrait`: 185 pixels wide, or 632 high with `large`.

Creators of a series are part of its crew. The best known jobs come first, because the crew stops at 20 rows. The work of a person comes from one request, `person/{id}/combined_credits`. Left out: adult titles, talk shows, news and the jobs *Thanks* and *In Memory Of*. The answer may be up to 256 Ki characters. It has its own queue, so a long list does not hold it up. All requests share one pace. [What StreamCore does with it](https://github.com/onassau/StreamCore/blob/develop/docs/technical/cast-and-crew.md).

Every answer has a size limit of 200 KB and is rejected as a whole when a field is unknown, duplicate or too large. No list tells whether a title is playable: Core decides that on the device. The service has no public endpoint to search other people's lists by name; use an address, a number, or a title that is in the list. References: [lists](https://developer.themoviedb.org/v4/reference/list-details), [movie lists](https://developer.themoviedb.org/reference/movie-lists), [rate limits](https://developer.themoviedb.org/docs/rate-limiting), [attribution](https://developer.themoviedb.org/docs/faq).

## Test evidence and next gates

Existing v1 fallback unchanged. Unit/MockWebServer fixtures remain synthetic. New instrumentation tests validate candidate payload bounds and correlation, discover the separately installed actual companion, check wrong pin, and assert unpaired STATUS and SEARCH are rejected. CI checks identical wire and signer helper source files in both APKs, builds/install companion for IPC-relevant emulator runs and runs the existing regression suite. This negative cross-APK test does not prove a successful authorized live search. Positive paired live UAT, process-death/cancellation scenarios, synthetic authorized end-to-end fixture and latency measurements remain required. Core neutrality and optimized release gates run at the version boundary. No new dependency or database migration.

## v2 optional capabilities — prefetch and refresh

Existing operation numbers unchanged. STATUS advertises prefetch,refresh when supported. PREFETCH (6): session UUID and ordered handle list (1–20 unique handles from session), one batch per session; acknowledgment followed by POSTER_EVENT (101) messages with version, session, handle and <=96 KiB validated static poster bytes. Core checks reply UID, session and handle. Three concurrent workers. DETAILS cancels other jobs, uses the selected prefetched poster if the path matches, and retrieves selected artwork concurrently. REFRESH (7): opaque externalId, previously selected title/kind/year and language, only after pinned host/extension checks. Reply has ordinary validated record; Core compares external ID, provider and known year before saving. No service-specific URL or credential crosses IPC. Older companions lack optional capabilities; manual search still available. See [matching specification](../history/intelligent-matching.md).
