# Building the Companion

[Handbook](../README.md) · [Maintainer guide](../../AGENTS.md) · [Security checks](../continuous-security.md)

An Android app of its own, package `nl.streamcore.metadata.tmdb`. Everything that knows TMDB lives here, outside StreamCore.

## Before you begin

- JDK 17
- Android SDK 35
- Gradle 8.9

## Building and testing

```sh
gradle :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Tests use invented data and need no key. GitHub also runs the Companion together with StreamCore. The integration tests are pinned to StreamCore source `9440aa1305c6bd3688a1e3aed766c96a6df5ad77`; the versions that would be published are tested together in the [Ecosystem Integration Gate](https://github.com/onassau/StreamCore/blob/develop/docs/ecosystem-gate.md).

## Pictures and drawings of the documentation

| What | Tool |
| --- | --- |
| Screens | [The real apps with the demo](../../tools/render/README.md) |
| Product panels | `node tools/showcase.mjs <fonts> <screens>` |
| Drawings | `python3 tools/explain.py` |
| Version tables and badges | `python3 tools/docs-check.py --write`, from `docs/versions.json` |

## Where it is going

![Now: lists, series and trailers. Next: tests on real phones. Later: devices share the lookups.](../diagrams/tour/roadmap.svg)

First tests on physical phones, then richer details and discovery. Later, paired devices should share what they looked up, so the service gets fewer requests. These are plans, not claims about the released app. [Roadmap of all apps](https://github.com/onassau/StreamCore/blob/develop/docs/development/roadmap.md)

## Next

[Branches](../branches.md) · [Signing](migration.md) · [The connection with StreamCore](../technical/headless-ipc.md)
