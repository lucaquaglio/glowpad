# Telecomando OLED

A native Android app to control the **Philips 65OLED803** TV (4K OLED, Android TV, 3-sided Ambilight) over Wi-Fi.

## Tech stack

Kotlin 2.5, Jetpack Compose with Material 3, Navigation 3, Hilt, coroutines and Flow, Ktor for the TV's JointSPACE API.
Versions live in [`gradle/libs.versions.toml`](gradle/libs.versions.toml); shared build setup lives in the
[`build-logic`](build-logic) convention plugins.

| Module | Purpose |
| --- | --- |
| `app` | Single activity, navigation, app-wide wiring |
| `core:designsystem` | Theme, colors, type and shared components from the mock |
| `core:model` | Plain Kotlin domain types |
| `core:network` | JointSPACE HTTP client (pure JVM) |
| `core:data` | Repositories, storage of paired TVs and credentials |
| `feature:pairing` | TV discovery and PIN pairing |
| `feature:remote` | Remote keys, volume, channels, power |
| `feature:ambilight` | Ambilight modes, colors and brightness |
| `feature:sources` | Inputs and apps |
| `feature:tiles` | Quick Settings tiles: power and mute |
| `core:testing` | Screenshots in both languages, with accessibility checks |
| `feature:widget` | Home screen widget: power, volume and Ambilight |
| `benchmark` | Baseline Profile and start-up benchmark |

## Build and run

Requirements: JDK 21 and the Android SDK (compile SDK 37.2, min SDK 26).

```bash
./gradlew :app:assembleDebug        # debug APK
./gradlew :app:installDebug         # install on a connected device or emulator
./gradlew testDebugUnitTest test    # unit and Robolectric UI tests
./gradlew ktlintCheck detekt lint   # style and static analysis
```

### Start-up performance

`app/src/release/generated/baselineProfiles` lists the code that Android compiles when the app is installed. Record it
again after larger changes to the screens, on an emulator (Android 13 or later, in English):

```bash
python3 tools/fake-tv/fake_tv.py --pin 1234        # the recording pairs with this TV, at 10.0.2.2
./gradlew :app:generateReleaseBaselineProfile
./gradlew :benchmark:connectedBenchmarkReleaseAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.lucaquaglio.telecomando.benchmark.StartupBenchmark -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR
```

Both install the release build on **every** connected device, and recording deletes that build's data and pairings. Set
`ANDROID_SERIAL` to choose one. On a phone leave out `suppressErrors`. Times from an emulator show differences between
builds, not how fast a phone is.

## Workflow

Each roadmap work item (WI-NN) is one pull request from a `wi-NN-short-name` branch, squash-merged into `main`.
[CI](.github/workflows/ci.yml) runs ktlint, detekt, unit and Robolectric tests, Android Lint and the debug build on
every pull request; Renovate opens grouped dependency updates on Monday mornings.

A tag such as `v1.2.3` builds a signed app bundle for Google Play: see [Releasing](docs/release.md).
The store texts and pictures are in [`docs/store`](docs/store/listing.md), next to the [privacy policy](docs/privacy-policy.md).

## Design

The approved UI mock lives in `design/`:

- `Connect.dc.html`: pairing with the TV using the PIN shown on screen.
- `Main.dc.html`: the remote, with three tabs (Remote, Ambilight, Sources).
- `canvas.json`: how the screens are laid out on the design canvas.

The `.dc.html` files are the source of a Claude design canvas and don't open on their own in a browser.

Style: background `#17151F`, surfaces `#221F2C`, borders `#34303F`, text `#F2EFF7`, secondary text `#A9A3B8`,
font Hanken Grotesk. The signature element is a small TV at the top of the screen whose Ambilight glow changes color
with the selected mode.

## Talking to the TV

The app speaks Philips JointSPACE API v6 over HTTPS on port 1926 with PIN pairing and HTTP digest auth.
[ADR 0001](docs/adr/0001-talk-to-the-tv-over-jointspace.md) lists the calls it uses and how they behaved on the real TV.
