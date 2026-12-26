# Screenshots and end-to-end check

Runs the real StreamCore Core and the real metadata service of this companion in one JVM (Robolectric, native graphics), on the demo data of both. The test imports the demo provider, looks up every title through the ordinary add-on connection, bundles the streams, opens the app and photographs its screens. It fails when a listing does not find its film or series, or when a screen lacks what it should show.

```sh
cd ../StreamCore
gradle -I ../StreamCore-MetadataCompanion/tools/render/render.init.gradle.kts \
  -Drender.companion="$(realpath ../StreamCore-MetadataCompanion)" \
  :app:testDebugUnitTest --tests '*RenderTest'
```

The pictures appear in `StreamCore/build/render/`, at twice the density of a 411 dp wide phone.

This lives here because Core must not know any add-on by name. It is an init script: neither app build changes, and nothing of it reaches an APK.

What is replaced, and therefore not checked here: the Android key store, the separate processes with their signatures (`HostPairing`), and playback. Those need a device.
