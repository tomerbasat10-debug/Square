# Testing Square

Three kinds of tests guard the app while its foundation is rebuilt: screenshot
tests that lock the look, characterisation tests that record today's
behaviour, and a performance baseline. The first two run on any machine and in
CI, without a phone; the benchmarks need one.

## Running everything on the JVM

```bash
./gradlew :app:testDebugUnitTest          # all unit tests
./gradlew :app:verifyRoborazziDebug       # the same, failing on any pixel change
./gradlew :app:recordRoborazziDebug       # re-record the reference screenshots
```

Neither needs the Rust toolchain: unit tests do not build the native core.

## Screenshot tests (Roborazzi)

`app/src/test/java/dev/lelonio/square/screenshots/` renders the real screens
with made-up content (`Fixtures.kt`) under Robolectric and compares them with
the PNGs in `app/src/test/screenshots/`. Any difference fails
`verifyRoborazziDebug`, and the comparison images are written to
`app/build/outputs/roborazzi/`.

Each screen is captured in three looks (`Look` in `ScreenshotHarness.kt`):
dark and light with the default iOS 27 glass, and dark with the classic glass.

Covered: Home (signed in and signed out), Library, Search, New, Radio, a
playlist, an album and an artist page, the mini player, the open player and
the queue.

Not covered yet: Settings. It builds SquareApplication's YouTube account store,
which needs the Android Keystore, and Robolectric has none. It becomes testable
once the screen reads its state from a ViewModel (milestone M3).

When a change is *meant* to alter the look, re-record and commit the new PNGs
in the same pull request, so the review shows the before and after.

How the screens are run:

- `robolectric.properties` beside the tests fixes the phone size, API level
  and the instrumented packages. The native bridges are instrumented, so their
  `System.loadLibrary` and native calls do nothing and answer null, 0 or false,
  as if the engine had not connected yet.
- `ShadowSoloistRuntime` stands in for the Soloist runtime check, which reads
  a native library directory Robolectric does not have.
- `ShadowNetworkWatch` keeps SquareApplication from starting its network
  watch and SessionKeeper's reconnect loop. With no engine, that loop set the
  process-wide `OfflineMode` on its own schedule, and the offline banner then
  appeared in whichever later capture it overlapped. The harness also resets
  `OfflineMode` before every capture.
- The glass times some fades on the wall clock rather than the test clock, so
  each capture also waits 1.2 s of real time before the last frames are drawn.
- Images are never fetched: every artwork URL in the fixtures is null, so each
  picture shows its placeholder and every run draws the same pixels.
- The compose clock is stopped and advanced by a fixed two seconds before each
  capture, so animations always land on the same frame.

## Characterisation tests

They record what the code does today, quirks included, so code that moves can
be checked against it. A failure means behaviour changed; if that is the
point of the change, update the test in the same pull request.

- `playback/PlayQueueTest` and `PlayQueueCharacterisationTest`: the queue,
  play next, shuffle and unshuffle, smart shuffle, the context flags.
- `ui/PlaySelectionTest`: what a tap on a list plays (offline filtering, the
  phone's files versus Spotify, local entries, where the tapped song lands,
  the window sent to another Connect device). The rules were moved unchanged
  from `MainActivity.play()` into `PlaySelection`.
- `ui/PageHistoryTest`: the detail page history (back through pages, the
  limit of 12, clearing from a tab, a page closing while the next one opens).
  Moved unchanged from `MainViewModel` into `PageHistory`.

## Performance baseline (Macrobenchmark)

The `:benchmark` module measures the `dev` build, which is release without
the shrinker and profileable:

- `StartupBenchmark.coldStartToHome`: cold start until the home page has
  scrollable content. Run it once with Spotify selected and once with
  YouTube Music for both baselines.
- `ScrollBenchmark.scrollLongPlaylist`: frame times while flinging through
  the first playlist in the library (Liked Songs on most accounts).
- `PlayerBenchmark.openAndClosePlayer`: frame times for opening the player
  from the mini player and closing it.

They need a phone (Android 9 or newer) that is signed in, set to English, and
has something in its library:

```bash
./gradlew :benchmark:connectedDevAndroidTest
```

Results are in
`benchmark/build/outputs/connected_android_test_additional_output/`. Keep the
JSON from a run on `main` as the baseline each milestone is compared with.
