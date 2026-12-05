# Streamo TV

[English](README.md) · **Deutsch**

Streamo TV ist eine inoffizielle Android-WebView-App für den Fernseher. Sie bündelt S.to, Filmo und AniWorld in einer Galerie für die Fernbedienung. Eigene HTTPS-Websites lassen sich als Shortcuts speichern. Webseiten und Player werden direkt von den Anbietern geladen.

[Streamo TV 1.6.0 herunterladen](downloads/streamo-tv-1.6.0.apk) · [SHA-256-Prüfsumme](downloads/streamo-tv-1.6.0.apk.sha256)

## Bedienung

- Wähle oben rechts im Startmenü **Sprache · DE / EN**. Streamo merkt sich deine Auswahl. Die Webseiten bestimmen ihre Sprache selbst.
- Mit Pfeiltasten und **OK** öffnest du die Anbieter. S.to verwendet standardmäßig `http://186.2.175.5/`. Unter **Adresse** kannst du das ändern.
- Mit **↓ → Website hinzufügen** speicherst du einen HTTPS-Shortcut. Bei eigenen Kacheln steht **Website entfernen** zur Verfügung. Ab vier Kacheln wird die Galerie zum Karussell.
- **☰** öffnet das App-Menü mit Mausmodus und Vollbild. Langes **OK** schaltet ebenfalls das Player-Vollbild um.

## Screenshots

| Galerie | Website hinzufügen | App-Menü |
| --- | --- | --- |
| ![Anbietergalerie](docs/screenshots/galerie.png) | ![Dialog zum Hinzufügen einer Website](docs/screenshots/website-hinzufuegen.png) | ![Streamo-Menü über der Website](docs/screenshots/streamo-overlay.png) |

Die Screenshots zeigen die deutsche Oberfläche vor Einbau der Sprachwahl.

## Kompatible Geräte

Die APK setzt **Android 7.0 (API 24) oder neuer** und erlaubtes Sideloading voraus. Ob die App installierbar ist, sagt noch nichts über die Wiedergabe bei einzelnen Anbietern aus.

| Plattform | Modelle |
| --- | --- |
| Amazon Fire TV | Fire TV Stick 4K Plus (2025), 4K Max (2021 und 2023), 4K (2018 und 2023), Stick HD mit Alexa-Sprachfernbedienung (2024), Stick (3. Gen., 2020) und Stick Lite (2020) |
| Google TV | Google TV Streamer (4K), Chromecast mit Google TV (4K und HD) |

Fire TV Stick 4K Select (2025), Fire TV Stick HD (2026) und Fire TV Stick 4K (3. Gen., 2026) laufen unter Vega OS und können diese Android-APK nicht installieren. Der Fire TV Stick 4K Plus wurde für die Entwicklung verwendet. Die Google-TV-Modelle erfüllen die Android-Voraussetzungen. Die Wiedergabe in Streamo wurde darauf bisher nicht geprüft.

[Amazon-Modellkennungen und OS-Versionen](https://developer.amazon.com/docs/device-specs/identify-fire-tv-devices.html) · [Google-TV- und Chromecast-Firmware](https://support.google.com/chromecast/answer/7124014) · [Android-ADB](https://developer.android.com/tools/adb)

## Installation per ADB

Auf dem Fire TV gegebenenfalls unter **Mein Fire TV → Info** siebenmal den Gerätenamen auswählen, um die Entwickleroptionen einzublenden. **ADB-Debugging** einschalten, verbinden und die Abfrage auf dem Fernseher bestätigen:

```sh
adb connect FIRE_TV_IP:5555
adb -s FIRE_TV_IP:5555 install -r streamo-tv-1.6.0.apk
```

Auf Google TV unter **Einstellungen → System → Info** siebenmal den Android-TV-Build auswählen. In den Entwickleroptionen Debugging einschalten und IP und Port des Geräts verwenden. Zeigt **Drahtloses Debugging** Daten zur Kopplung an, zuerst `adb pair IP:KOPPLUNGSPORT`, dann `adb connect IP:DEBUGPORT` ausführen. Anschließend die APK mit `adb install -r streamo-tv-1.6.0.apk` installieren.

## Lokal bauen

`JAVA_HOME` und `ANDROID_HOME` setzen. Benötigt werden JDK 17 oder 21 und Android SDK Platform 35 mit Build Tools 35.0.0.

```sh
./gradlew -PstreamoLauncher assembleRelease testReleaseUnitTest lintRelease
```

Unter Windows `gradlew.bat` verwenden. Die APK liegt unter `app/build/outputs/apk/release/`. Für Updates müssen Paket-ID (`de.stotv.app.streamo`) und Signierschlüssel übereinstimmen. Für eine eigene Signierung siehe `scripts/build-apk.sh`.
