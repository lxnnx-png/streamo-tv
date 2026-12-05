# Streamo TV

**English** · [Deutsch](README.de.md)

Streamo TV is an unofficial TV browser for Fire TV and Google TV. Open S.to, AniWorld and Filmo from a remote-friendly start menu, or build your own collection of website shortcuts.

[Download Streamo TV 1.7.0](downloads/streamo-tv-1.7.0.apk) · [SHA-256 checksum](downloads/streamo-tv-1.7.0.apk.sha256)

## Start menu

- Use the arrow buttons to select a service and press **OK** to open it. A moving glow marks the selection. With four or more entries, the row becomes a carousel and the active entry moves to the center.
- Choose **DE / EN** in the top-right corner to switch the app between German and English. Streamo remembers your choice. Websites manage their own language.
- Select **+ Add website** to enter an HTTPS address and an optional name. To remove an entry you added, select it and choose **Remove website**. Shortcuts stay on your device.

## Which websites work?

You can add any valid HTTPS address. Most ordinary websites that run in your device’s Android WebView can be opened as shortcuts, including sites outside the built-in selection. Websites with layouts designed for touch may be easier to use in mouse mode. The device’s WebView, available codecs, DRM, sign-in requirements and the site’s own browser restrictions determine whether a specific feature or video works.

## Menu inside a website

Press **☰** to open the floating menu over a softly blurred page preview. The menu offers **Mouse → Reload → Player fullscreen → Providers → Address → Help**. Press **Back** to close it. In mouse mode, the arrows move the pointer and **OK** clicks. Hold **OK** for a shortcut to player fullscreen where supported.

**Providers** returns to the start menu. **Address** changes the S.to start address, which defaults to `http://186.2.175.5/`.

## Screenshots

Screenshots captured on Fire TV using the German interface.

| Start menu | Language selection |
| --- | --- |
| ![Panorama start menu](docs/screenshots/galerie.png) | ![German and English language choices](docs/screenshots/sprachauswahl.png) |

| Add a website | Menu inside a website |
| --- | --- |
| ![HTTPS address and optional name](docs/screenshots/website-hinzufuegen.png) | ![Floating menu and blurred website preview](docs/screenshots/streamo-overlay.png) |

| Remove a shortcut | S.to start address | Remote control help |
| --- | --- | --- |
| ![Remove website confirmation](docs/screenshots/website-entfernen.png) | ![Edit the S.to start address](docs/screenshots/adresse.png) | ![Remote control shortcuts and mouse mode](docs/screenshots/fernbedienung.png) |

## Compatible devices

The APK requires **Android 7.0 (API 24) or newer** and permission to sideload apps. Installation compatibility does not guarantee playback for every provider.

| Platform | Models |
| --- | --- |
| Amazon Fire TV | Fire TV Stick 4K Plus (2025), 4K Max (2021 and 2023), 4K (2018 and 2023), Stick HD with Alexa Voice Remote (2024), Stick (3rd gen, 2020) and Stick Lite (2020) |
| Google TV | Google TV Streamer (4K), Chromecast with Google TV (4K and HD) |

Fire TV Stick 4K Select (2025), Fire TV Stick HD (2026) and Fire TV Stick 4K (3rd gen, 2026) run Vega OS and cannot install this Android APK. The Fire TV Stick 4K Plus was used during development. The Google TV entries meet the Android requirements, with in-app playback still unverified.

[Amazon device identifiers and OS versions](https://www.developer.amazon.com/docs/device-specs/identify-fire-tv-devices) · [Google TV and Chromecast firmware and OS information](https://support.google.com/chromecast/answer/7124014) · [Android ADB](https://developer.android.com/tools/adb)

## Installation on FireTV

On Fire TV, reveal Developer Options by selecting the device name seven times under **My Fire TV → About** if the menu is hidden. Enable **ADB debugging**, then connect and accept the prompt on the TV:

```sh
adb connect FIRE_TV_IP:5555
adb -s FIRE_TV_IP:5555 install -r streamo-tv-1.7.0.apk
```

On Google TV, reveal Developer Options under **Settings → System → About** by selecting the Android TV OS build seven times. Enable debugging and use the IP address and port reported by the device. If Wireless debugging displays pairing details, first run `adb pair IP:PAIRING_PORT`, then `adb connect IP:DEBUGGING_PORT`. Install with `adb install -r streamo-tv-1.7.0.apk`.

## Build locally

Set `JAVA_HOME` and `ANDROID_HOME`. Use JDK 17 or 21 and Android SDK Platform 35 with Build Tools 35.0.0.

```sh
./gradlew -PstreamoLauncher assembleRelease testReleaseUnitTest lintRelease
```

Use `gradlew.bat` on Windows. The APK is written to `app/build/outputs/apk/release/`. Updates require the same package ID (`de.stotv.app.streamo`) and signing key. For custom signing, see `scripts/build-apk.sh`.

## Contributors

[lxnnx-png](https://github.com/lxnnx-png) leads the project, shapes the design and tests on Fire TV. [OpenAI Codex](https://openai.com/codex/) assisted with implementation and documentation.
