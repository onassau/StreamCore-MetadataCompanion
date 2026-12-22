# StreamCore MetadataCompanion — v0.1.7-alpha

Adaptive API pacing and the supplied new launcher icon: [v0.1.7-alpha](docs/releases/v0.1.7-alpha.md).
Standalone Android app, package `nl.streamcore.metadata.tmdb`, versionCode 7. Core remains provider-neutral and does not compile this project. This is a private debug UAT candidate, not an official release.

## Companion experience (v0.1.6-alpha)

First launch guides welcome, own TMDB token and attribution, optional trailer sources, secure StreamCore pairing and actual readiness. Configured upgrades retain their existing encrypted token, logo, review and pairing and land on the expandable Material 3 dashboard. System, light and dark themes; Dutch and English. See [release scope and physical acceptance](docs/releases/v0.1.6-alpha.md). Trailer discovery and live source checks are not yet available; source opt-in does not claim readiness.

## Setup and acceptance

1. Install the separate companion APK from the **StreamCore-MetadataCompanion-debug** CI artifact ZIP after successful validation. Install a compatible Core v0.5.4-alpha build separately. Do not uninstall a signed Core installation or replace its signing key to force an upgrade.
2. Open the companion from its launcher. Register for your own API Read Access Token in [TMDB account API settings](https://www.themoviedb.org/settings/api). Review the actual terms at registration, [official API documentation](https://developer.themoviedb.org/docs/getting-started), and [attribution requirements](https://developer.themoviedb.org/docs/faq).
3. Import an approved logo as PNG from [official logos and attribution](https://www.themoviedb.org/about/logos-attribution), preserving its colors and aspect ratio (lossless raster conversion if required). File stays on device; no unofficial asset is shipped. About/Credits and the prescribed notice are visible. Confirm the applicable terms permit this private use and transfer/display/cache in the separate Core app with attribution in the companion. If not confirmed, do not enable live lookup. This is not a legal review or approval from TMDB.
4. Paste the token into the secure token dialog on your device. It is encrypted using AES-256-GCM and Android Keystore. Do not share it in chat, logs, or repository secrets.
5. In Core long-press a movie/series, choose metadata, then select the companion. Press Search, choose a result, optionally download artwork, review and return the selected match. Core requires a second explicit approval before caching.
6. Verify title/year/rating/votes, overview, genres, runtime, original language, region-qualified classification where unambiguous, season count, cast/crew, companies, related titles and descriptive trailers. Verify filters and deletion, wrong-year/cancel, wrong token, no network and artwork failure. Episode-level details and an operational trailer handler remain out of scope for this candidate.
7. Delete the token from the companion to revoke local use. Core metadata can be removed separately via its cache controls. If a debug signing certificate differs from a prior companion installation, export no credentials: uninstall only the companion after noting that its stored token/settings will be deleted.

## Network and privacy

Search requests are explicit and capped to the first 20 results. Selection fetches one detail response with append_to_response; no catalog-wide search. Optional poster and backdrop downloads use fixed HTTPS CDN origin, no token, no redirects and bounded content; static JPEG output fits the host IPC limits. Only title/type/year/language are sent during search. Selected external ID is used by the companion for details. No IPTV URLs/accounts or viewing history leave Core. API returns are untrusted; no raw trailer URL or video key is sent to Core. HTTP 429 causes backoff shared by search and detail in the current activity instance. No automatic retries or telemetry. No background enrichment. No token supplied to CI.

## Build and tests

JDK 17, Android SDK 35, Gradle 8.9:
`gradle :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.
Synthetic MockWebServer tests cover search, details, mapping, bounds, rejection and rate limiting. CI verifies the debug APK signature and uploads the versioned APK plus SHA256SUMS separately from Core. Physical end-to-end live API acceptance is still required.

## License and branding

Before live lookup, the owner must import an approved official logo as PNG (unmodified branding/aspect ratio; file local, max 512 KiB), enter their own API Read Access Token, and confirm the applicable API terms permit this private integration, including local caching, artwork handling and transfer/display by the separate host with attribution confined to the add-on. The official attribution file could not be retrieved during implementation, so it is not bundled. If host-side branding is required or rights are unclear, leave the integration disabled. The acknowledgment is not legal proof or provider approval. Public APK distribution authorized by repository owner on 2026-12-22; F-Droid submission is not approved by this decision.

The owner confirmed API terms/attribution, image and cache rights review for this distribution; F-Droid classification requires separate review. No provider-specific name or dependency is added to Core. Official references: https://developer.themoviedb.org/docs/search-and-query-for-details and https://developer.themoviedb.org/docs/authentication-application.

## v0.1.2-alpha headless service

Install with Core v0.5.5.2-alpha. Existing token/logo/review remain if Android permits an in-place update with the same signing certificate. In Core's metadata dialog choose the compatible service, select Koppelen / instellen, verify the calling package and signer displayed in this add-on and authorize once. Return to Core and use Zoeken binnen StreamCore. Choose a candidate in Core; details and artwork are requested automatically and saved there. Use the add-on launcher to revoke headless access or update credentials. Old Activity lookup remains manual fallback. No live token in CI. See [generic v2 specification](docs/headless-ipc.md). Full paired UAT and parallel thumbnail prefetch remain pending.

## v0.1.3-alpha

Install with Core v0.5.5.3-alpha. Existing configuration and host authorization remain if same signer and application data preserved. Enable automatic metadata in Core after pairing. Search candidates appear in Core; poster prefetch (three parallel workers), selected artwork reuse and refresh by remembered opaque ID are implemented. Private UAT only. See [matching specification](docs/intelligent-matching.md). CI and device timings pending.


## Independent repository

Source checkpoint: StreamCore commit `bc0741c79c21014982082cb822570af0ca576692`. Package ID, protocol and application source retained. Repository owner confirmed provider rights and authorized public source and APK distribution on 2026-12-22. This is the owner's documented decision, not an independent legal assessment. CI never requires live API tokens. See [migration and release policy](docs/migration.md).
