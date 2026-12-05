# Streamo TV

**English** · [Deutsch](README.de.md)

Streamo TV is an unofficial Android WebView app for watching S.to, Filmo and AniWorld on a TV with a remote. You can also save your own HTTPS shortcuts. Websites and their players are loaded from their respective providers.

[Download Streamo TV 1.6.0](downloads/streamo-tv-1.6.0.apk) · [SHA-256 checksum](downloads/streamo-tv-1.6.0.apk.sha256)

## Getting started

- Choose **Language · DE / EN** in the top-right corner of the start menu. Streamo saves your choice. Each website controls its own language.
- Use the arrows and **OK** to open a provider. S.to defaults to `http://186.2.175.5/`. You can change it under **Address**.
- Press **↓** and choose **Add website** to add an HTTPS shortcut. Select a custom shortcut to see **Remove website**. The gallery becomes a carousel when it has four or more tiles.
- Press **☰** for the in-app menu, including mouse mode and fullscreen. Holding **OK** also toggles player fullscreen.

## Screenshots

| Gallery | Add a website | In-app menu |
| --- | --- | --- |
| ![Provider gallery](docs/screenshots/galerie.png) | ![Add website dialog](docs/screenshots/website-hinzufuegen.png) | ![Streamo menu over the website](docs/screenshots/streamo-overlay.png) |

These screenshots show the German interface before the language switch was added.

## Compatible devices

The APK requires **Android 7.0 (API 24) or newer** and permission to sideload apps. Installation compatibility does not guarantee playback for every provider.

| Platform | Models |
| --- | --- |
| Amazon Fire TV | Fire TV Stick 4K Plus (2025), 4K Max (2021 and 2023), 4K (2018 and 2023), Stick HD with Alexa Voice Remote (2024), Stick (3rd gen, 2020) and Stick Lite (2020) |
| Google TV | Google TV Streamer (4K), Chromecast with Google TV (4K and HD) |

Fire TV Stick 4K Select (2025), Fire TV Stick HD (2026) and Fire TV Stick 4K (3rd gen, 2026) run Vega OS and cannot install this Android APK. The Fire TV Stick 4K Plus was used during development. The Google TV entries meet the Android requirements, with in-app playback still unverified.

[Amazon device identifiers and OS versions](https://developer.amazon.com/docs/device-specs/identify-fire-tv-devices.html) · [Google TV and Chromecast firmware and OS information](https://support.google.com/chromecast/answer/7124014) · [Android ADB](https://developer.android.com/tools/adb)

## Sideload with ADB

On Fire TV, reveal Developer Options by selecting the device name seven times under **My Fire TV → About** if the menu is hidden. Enable **ADB debugging**, then connect and accept the prompt on the TV:

```sh
adb connect FIRE_TV_IP:5555
adb -s FIRE_TV_IP:5555 install -r streamo-tv-1.6.0.apk
```

On Google TV, reveal Developer Options under **Settings → System → About** by selecting the Android TV OS build seven times. Enable debugging and use the IP address and port reported by the device. If Wireless debugging displays pairing details, first run `adb pair IP:PAIRING_PORT`, then `adb connect IP:DEBUGGING_PORT`. Install with `adb install -r streamo-tv-1.6.0.apk`.

## Build locally

Set `JAVA_HOME` and `ANDROID_HOME`. Use JDK 17 or 21 and Android SDK Platform 35 with Build Tools 35.0.0.

```sh
./gradlew -PstreamoLauncher assembleRelease testReleaseUnitTest lintRelease
```

Use `gradlew.bat` on Windows. The APK is written to `app/build/outputs/apk/release/`. Updates require the same package ID (`de.stotv.app.streamo`) and signing key. For custom signing, see `scripts/build-apk.sh`.
