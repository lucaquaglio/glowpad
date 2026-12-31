<div align="center">

<img src="docs/store/feature.png" alt="Glowpad" width="720">

### Your Philips Android TV, Ambilight included, from your phone.

[![CI](https://github.com/lucaquaglio/glowpad/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/lucaquaglio/glowpad/actions/workflows/ci.yml)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-2EC5D3?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-9B5CFF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-FF7A3D?logo=jetpackcompose&logoColor=white)
![English and Italian](https://img.shields.io/badge/languages-English_%C2%B7_Italian-4A4558)
[![License: Apache 2.0](https://img.shields.io/badge/license-Apache_2.0-2EC5D3)](LICENSE)

[Features](#features) · [Compatibility](#compatibility) · [Getting started](#getting-started) · [Architecture](#architecture) · [Contributing](#contributing) · [License](#license)

</div>

Glowpad is a native Android remote that talks straight to your TV over your home network. No account, no ads, no
tracking, and no server in between.

<table>
  <tr>
    <td><img src="docs/store/en-US/1-remote.png" alt="Remote tab: arrows, OK, volume, channels and app shortcuts" width="200"></td>
    <td><img src="docs/store/en-US/2-ambilight.png" alt="Ambilight tab: modes, fixed colors and brightness" width="200"></td>
    <td><img src="docs/store/en-US/3-sources.png" alt="Sources tab: TV, HDMI 1 to 4 and USB" width="200"></td>
    <td><img src="docs/store/en-US/4-pairing.png" alt="Pairing: the TVs found on the network" width="200"></td>
  </tr>
</table>

## Features

- 🎮 **Remote:** arrows, OK, Back, Home, Menu, volume, channels, mute and power. The phone's volume keys work too.
- 🌈 **Ambilight:** follow the video or the audio, pick a fixed color, choose Lounge, and set the brightness.
- 📺 **Sources and apps:** switch between TV, HDMI and USB, and open Netflix, YouTube or Prime Video.
- 📦 **Install apps:** send an APK from the phone to the TV, once debugging is turned on there. Only in debug builds, not
  in the version for Google Play (not yet tried on the real TV).
- ⚡ **Widget and Quick Settings tiles:** power, volume, mute and Ambilight without opening the app.
- 🏠 **More than one TV:** pair them all and switch between them.
- 🔒 **Private by design:** pairings are encrypted on the phone, and commands go only to your TV. See the
  [privacy policy](docs/privacy-policy.md).

## Compatibility

| | Requirement |
| --- | --- |
| **TV** | Philips with Android TV and JointSPACE API v6, generally models from 2016 on |
| **Phone** | Android 8.0 (API 26) or later |
| **Network** | Phone and TV on the same home network; the TV can use Wi-Fi or cable |

Glowpad is developed on a **Philips 65OLED803**, the only model tried so far. Others may work only in part, and
Philips TVs without Android TV aren't supported.

On the real TV, waking it after a long standby and the HDMI 2 to 4 and USB inputs are still to be confirmed.
[ADR 0001](docs/adr/0001-talk-to-the-tv-over-jointspace.md) lists what was tested and what is still open.

## Getting started

You need JDK 21 and the Android SDK (compile SDK 37.2).

```bash
git clone https://github.com/lucaquaglio/glowpad.git
cd glowpad
./gradlew :app:installDebug         # install on a connected device or emulator
```

Then open the app, pick your TV and enter the code it shows.

### No TV at hand?

A simulated TV lets you try every screen on an emulator. It needs Python 3 and `openssl`:

```bash
python3 tools/fake-tv/fake_tv.py --pin 1234
```

In the app, enter `10.0.2.2` as the TV's IP address, then `1234` as the code.

### Useful commands

| Command | What it does |
| --- | --- |
| `./gradlew :app:assembleDebug` | Builds the debug APK |
| `./gradlew testDebugUnitTest test` | Runs unit and Robolectric UI tests |
| `./gradlew verifyRoborazziDebug` | Compares the screens with the saved screenshots |
| `./gradlew ktlintCheck detekt lint` | Checks style and runs static analysis |

<details>
<summary><b>Start-up performance: recording the Baseline Profile</b></summary>

`app/src/release/generated/baselineProfiles` lists the code that Android compiles when the app is installed. Record it
again after larger changes to the screens, on an emulator (Android 13 or later, in English):

```bash
python3 tools/fake-tv/fake_tv.py --pin 1234        # the recording pairs with this TV, at 10.0.2.2
./gradlew :app:generateReleaseBaselineProfile
./gradlew :benchmark:connectedBenchmarkReleaseAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.lucaquaglio.glowpad.benchmark.StartupBenchmark -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR
```

Both install the release build on **every** connected device, and recording deletes that build's data and pairings. Set
`ANDROID_SERIAL` to choose one. On a phone leave out `suppressErrors`. Times from an emulator show differences between
builds, not how fast a phone is.

</details>

## Architecture

A single-activity, multi-module app: features don't depend on each other, and only `core:network` speaks to the TV's API.

```mermaid
flowchart LR
    app[app] --> screens["feature: pairing · remote<br>ambilight · sources · install"]
    app --> quick["feature: tiles · widget"]
    screens --> data[core:data]
    quick --> data
    screens --> ds[core:designsystem]
    quick --> ds
    data --> network[core:network]
    network --> model[core:model]
    network -- "HTTPS :1926" --> tv(["Philips TV<br>JointSPACE v6"])
    network -- "ADB :5555" --> tv
```

| Module | Purpose |
| --- | --- |
| `app` | Single activity, navigation, app-wide wiring |
| `core:designsystem` | Theme, colors, type and shared components |
| `core:model` | Plain Kotlin domain types |
| `core:network` | JointSPACE HTTP client and ADB installer (pure JVM) |
| `core:data` | Repositories, storage of paired TVs and credentials |
| `core:testing` | Screenshots in both languages, with accessibility checks |
| `feature:pairing` | TV discovery and PIN pairing |
| `feature:remote` | Remote keys, volume, channels, power |
| `feature:ambilight` | Ambilight modes, colors and brightness |
| `feature:sources` | Inputs and apps |
| `feature:install` | Installing an APK on the TV |
| `feature:tiles` | Quick Settings tiles: power and mute |
| `feature:widget` | Home screen widget: power, volume and Ambilight |
| `benchmark` | Baseline Profile and start-up benchmark |

**Built with** Kotlin, Jetpack Compose with Material 3, Navigation 3, Hilt, coroutines and Flow, Ktor, DataStore and
Glance. Versions live in [`gradle/libs.versions.toml`](gradle/libs.versions.toml), shared build setup in the
[`build-logic`](build-logic) convention plugins.

**Talking to the TV:** JointSPACE v6 over HTTPS, with PIN pairing and HTTP digest auth. The app pins the TV's
certificate at pairing, so it recognizes the same TV even when its address changes.

## Contributing

Each change is one pull request, squash-merged into `main`; roadmap items (WI-NN) use a `wi-NN-short-name` branch.
[CI](.github/workflows/ci.yml) runs ktlint, detekt, unit and Robolectric tests, screenshot tests, Android Lint and the
debug build on every pull request. Renovate opens grouped dependency updates on Monday mornings.

| Document | What's inside |
| --- | --- |
| [ADR 0001](docs/adr/0001-talk-to-the-tv-over-jointspace.md) | The TV calls the app uses and how they behaved on the real TV |
| [ADR 0002](docs/adr/0002-install-apps-over-adb.md) | How the app installs an APK on the TV |
| [Releasing](docs/release.md) | How a tag such as `v1.2.3` becomes a signed bundle on Google Play |
| [Store listing](docs/store/listing.md) | Google Play texts and pictures |
| [Design mock](design) | Source of the approved UI mock, a Claude design canvas that doesn't open on its own in a browser |

## License

Copyright 2026 Luca Quaglio. Licensed under the [Apache License 2.0](LICENSE), which doesn't grant rights to the Glowpad
name. The Hanken Grotesk font has its own license, the
[SIL Open Font License](core/designsystem/licenses/HankenGrotesk-OFL.txt).

## Disclaimer

Glowpad is an independent app. It is **not made, endorsed or supported by Philips, TP Vision or Google**. Philips and
Ambilight are trademarks of their owners, as are the other product names mentioned here.
