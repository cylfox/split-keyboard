<p align="center">
  <img src="docs/logo.svg" width="128" alt="Split Keyboard logo">
</p>

<h1 align="center">Split Keyboard</h1>

<p align="center">
  An Android keyboard split in two, so you can type with your thumbs on a landscape handheld.<br>
  Made for the Retroid Pocket 6.
</p>

<p align="center">
  <a href="https://github.com/cylfox/split-keyboard/releases/latest"><b>Download the latest APK</b></a>
</p>

![The keyboard under its size sliders, with the accents of the letter e open](docs/accents.png)

## Features

- **Two halves at the screen edges.** The app stays visible between them, and touches in the gap go to the app.
- **Spanish and English on one layout**, with an Ñ key, accents and a number row that is always there.
- **Built for fast thumbs.** Overlapping presses keep their order, and only the keys you press are redrawn.
- **Adjustable while you look at it**: key width and height, distance from the bottom and sides, opacity and vibration strength.
- **Symbols and emoji** pages, split in two as well.
- **Light and dark**, following the system theme.
- **Private.** It has no internet permission. It has no suggestions or autocorrect either: it types what you press.

![The emoji page, also split in two](docs/emoji.png)

## Install

Needs Android 11 or later. It has only been tested on a Retroid Pocket 6 with Android 13.

1. Download the APK from the [latest release](https://github.com/cylfox/split-keyboard/releases/latest) and open it on the device.
2. Open **Split Keyboard** and follow the two steps: turn the keyboard on, then choose it.
3. Tap **Open the keyboard** and drag the sliders until the keys fit your thumbs.

After an update, the first tap on a text box may not open the keyboard. Tap it again.

## Gestures

| Do this | To |
|---|---|
| Hold a letter, then slide | Pick an accent |
| Hold `.` | Pick `?` `!` `¿` `¡` `:` `…` |
| Slide on the space bar | Move the cursor |
| Tap shift twice | Turn on caps lock |
| Hold delete | Delete faster and faster |
| Hold enter, or shift then enter | Start a new line where enter would send |
| Hold ☺ | Switch to another keyboard |
| Hold `?123` | Open the settings |
| Press back | Hide the keyboard |

If the keys cover something you need, such as a chat box, turn on **Move the app above the keyboard** in the settings.

## Build

Plain Java, with no Gradle and no libraries. You need:

- JDK 17 or later
- Python 3, available as `python`
- Bash (Git Bash on Windows)
- The Android SDK, with build tools and a platform

```bash
bash test/run.sh                          # touch and shift logic, no device needed
ANDROID_SDK=/path/to/sdk bash build.sh    # writes out/split-keyboard.apk
```

`ANDROID_SDK` defaults to `../android_sdk`, for both commands.

The build signs with `key.jks` and creates one if it is missing. An APK signed with a different key does not install over
a released one: uninstall the app first, which also erases its settings.

### Code

| File | What it does |
|---|---|
| `Keys.java` | Layout, touch and shift logic. Uses no Android classes, so it can be tested on a PC |
| `KeyboardView.java` | Drawing and touch input |
| `SplitIme.java` | The input method service: typing, enter, cursor and window |
| `Haptics.java` | Key vibration |
| `SettingsActivity.java` | Setup and settings screen |

## Release

1. Raise `versionCode` and set `versionName` in `AndroidManifest.xml`, then commit and push.
2. Push a tag with the same version:

   ```bash
   git tag -a 1.0.1 -m "Split Keyboard 1.0.1"
   git push origin 1.0.1
   ```

GitHub Actions then tests, builds, signs and publishes the APK. It signs with the `SIGNING_KEY_BASE64` repository secret,
which holds `key.jks` in base64, and stops if the signature is not the expected one.

In a fork, create your own key, store it in that secret and replace `CERT_SHA256` in `.github/workflows/release.yml` with
its fingerprint.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md).

## License

Copyright (C) 2026 cylfox. Released under the [GNU General Public License v3.0](LICENSE).
