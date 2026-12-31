# Screenshots and end-to-end check

Runs the real StreamCore Core and the real metadata service of this companion in one JVM (Robolectric, native graphics), on the demo data of both. The test imports the demo provider, looks up every title through the ordinary add-on connection, bundles the streams, opens the app and photographs its screens. It fails when a listing does not find its film or series, or when a screen lacks what it should show.

```sh
cd ../StreamCore
gradle -I ../StreamCore-MetadataCompanion/tools/render/render.init.gradle.kts \
  -Drender.companion="$(realpath ../StreamCore-MetadataCompanion)" \
  :app:testDebugUnitTest --tests '*RenderTest'
```

Add `-Drender.language=en` for the English app. The pictures appear in `StreamCore/build/render/`, at twice the density of a 411 dp wide phone.

## The screens of this app itself

```sh
gradle -I tools/render/own/own.init.gradle.kts -Drender.own="$PWD/tools/render/own" \
  :app:testDebugUnitTest --tests '*OwnRenderTest'
```

The pictures appear in `build/render/`. The state is invented: no token, no paired app and no network. `SyncRenderTest` above also makes the dialogs for the README of Synced Devices Mesh.

## Panels and drawings

Add `-Drender.plain=true` for StreamCore on its own: no add-on is connected, and the demo stays. The panels of the StreamCore README come from that run, because what an add-on brings is shown in the repository of that add-on.

`node tools/showcase.mjs <folder with @fontsource/inter> <folder with all pictures>` makes the panels of the README, `python3 tools/explain.py` the drawings. In StreamCore the pictures stand in `en/` and `nl/` of that folder, so that a Dutch panel shows the Dutch app.

`PageRenderTests.kt` photographs one part of the app per class: library, Time Machine, settings, profiles, help, watching on another device and two accounts at one provider.

This lives here because Core must not know any add-on by name. It is an init script: neither app build changes, and nothing of it reaches an APK.

What is replaced, and therefore not checked here: the Android key store, the separate processes with their signatures (`HostPairing`), and playback. Those need a device.
