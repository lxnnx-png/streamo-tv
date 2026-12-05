# Streamo TV

[English](README.md) · **Deutsch**

Streamo TV ist ein inoffizieller TV-Browser für Fire TV und Google TV. Öffne S.to, AniWorld und Filmo über ein Startmenü für die Fernbedienung oder stelle dir eine eigene Auswahl an Website-Shortcuts zusammen.

[Streamo TV 1.7.0 herunterladen](downloads/streamo-tv-1.7.0.apk) · [SHA-256-Prüfsumme](downloads/streamo-tv-1.7.0.apk.sha256)

## Startmenü

- Mit den Pfeiltasten wählst du einen Dienst aus und öffnest ihn mit **OK**. Ein Licht markiert die Auswahl. Ab vier Einträgen wird die Reihe zum Karussell, und der ausgewählte Eintrag rückt in die Mitte.
- Über **DE / EN** oben rechts schaltest du die App zwischen Deutsch und Englisch um. Streamo merkt sich deine Wahl. Jede Website bestimmt ihre Sprache selbst.
- Unter **+ Website hinzufügen** gibst du eine HTTPS-Adresse und bei Bedarf einen Namen ein. Wähle einen eigenen Eintrag aus und gehe auf **Website entfernen**, um ihn zu löschen. Die Shortcuts bleiben auf deinem Gerät.

## Welche Websites funktionieren?

Du kannst jede gültige HTTPS-Adresse hinzufügen. Die meisten gewöhnlichen Websites, die im Android WebView deines Geräts laufen, lassen sich so öffnen. Seiten, die für Touchscreens gestaltet sind, sind mit dem Mausmodus oft leichter zu bedienen. Ob einzelne Funktionen und Videos laufen, hängt vom WebView, den verfügbaren Codecs, DRM, Anmeldeverfahren und den Browser-Vorgaben der jeweiligen Website ab.

## Menü innerhalb einer Website

Mit **☰** öffnest du die schwebende Leiste über einer leicht verschwommenen Seitenvorschau. Die Reihenfolge ist **Maus → Neu laden → Player-Vollbild → Anbieter → Adresse → Hilfe**. Mit **Zurück** schließt du die Leiste. Im Mausmodus bewegen die Pfeiltasten den Zeiger, und **OK** klickt. Halte **OK** gedrückt, um direkt ins Player-Vollbild zu wechseln, sofern der Player es unterstützt.

**Anbieter** öffnet das Startmenü. Unter **Adresse** kannst du die S.to-Startadresse ändern. Standardmäßig ist `http://186.2.175.5/` eingestellt.

## Screenshots

Aufnahmen vom Fire TV mit deutscher Oberfläche.

| Startmenü | Sprachauswahl |
| --- | --- |
| ![Panorama-Startmenü](docs/screenshots/galerie.png) | ![Deutsch und Englisch zur Auswahl](docs/screenshots/sprachauswahl.png) |

| Website hinzufügen | Menü innerhalb einer Website |
| --- | --- |
| ![HTTPS-Adresse und optionaler Name](docs/screenshots/website-hinzufuegen.png) | ![Schwebende Leiste und verschwommene Seitenvorschau](docs/screenshots/streamo-overlay.png) |

| Shortcut entfernen | S.to-Startadresse | Fernbedienungshilfe |
| --- | --- | --- |
| ![Rückfrage zum Entfernen einer Website](docs/screenshots/website-entfernen.png) | ![S.to-Startadresse ändern](docs/screenshots/adresse.png) | ![Tastenbelegung und Mausmodus](docs/screenshots/fernbedienung.png) |

## Kompatible Geräte

Die APK setzt **Android 7.0 (API 24) oder neuer** und erlaubtes Sideloading voraus. Ob die App installierbar ist, sagt noch nichts über die Wiedergabe bei einzelnen Anbietern aus.

| Plattform | Modelle |
| --- | --- |
| Amazon Fire TV | Fire TV Stick 4K Plus (2025), 4K Max (2021 und 2023), 4K (2018 und 2023), Stick HD mit Alexa-Sprachfernbedienung (2024), Stick (3. Gen., 2020) und Stick Lite (2020) |
| Google TV | Google TV Streamer (4K), Chromecast mit Google TV (4K und HD) |

Fire TV Stick 4K Select (2025), Fire TV Stick HD (2026) und Fire TV Stick 4K (3. Gen., 2026) laufen unter Vega OS und können diese Android-APK nicht installieren. Der Fire TV Stick 4K Plus wurde für die Entwicklung verwendet. Die Google-TV-Modelle erfüllen die Android-Voraussetzungen. Die Wiedergabe in Streamo wurde darauf bisher nicht geprüft.

[Amazon-Modellkennungen und OS-Versionen](https://www.developer.amazon.com/docs/device-specs/identify-fire-tv-devices) · [Google-TV- und Chromecast-Firmware](https://support.google.com/chromecast/answer/7124014) · [Android-ADB](https://developer.android.com/tools/adb)

## Installation per ADB

Auf dem Fire TV gegebenenfalls unter **Mein Fire TV → Info** siebenmal den Gerätenamen auswählen, um die Entwickleroptionen einzublenden. **ADB-Debugging** einschalten, verbinden und die Abfrage auf dem Fernseher bestätigen:

```sh
adb connect FIRE_TV_IP:5555
adb -s FIRE_TV_IP:5555 install -r streamo-tv-1.7.0.apk
```

Auf Google TV unter **Einstellungen → System → Info** siebenmal den Android-TV-Build auswählen. In den Entwickleroptionen Debugging einschalten und IP und Port des Geräts verwenden. Zeigt **Drahtloses Debugging** Daten zur Kopplung an, zuerst `adb pair IP:KOPPLUNGSPORT`, dann `adb connect IP:DEBUGPORT` ausführen. Anschließend die APK mit `adb install -r streamo-tv-1.7.0.apk` installieren.

## Lokal bauen

`JAVA_HOME` und `ANDROID_HOME` setzen. Benötigt werden JDK 17 oder 21 und Android SDK Platform 35 mit Build Tools 35.0.0.

```sh
./gradlew -PstreamoLauncher assembleRelease testReleaseUnitTest lintRelease
```

Unter Windows `gradlew.bat` verwenden. Die APK liegt unter `app/build/outputs/apk/release/`. Für Updates müssen Paket-ID (`de.stotv.app.streamo`) und Signierschlüssel übereinstimmen. Für eine eigene Signierung siehe `scripts/build-apk.sh`.

## Mitwirkende

[lxnnx-png](https://github.com/lxnnx-png) leitet das Projekt, gestaltet die Oberfläche mit und testet auf dem Fire TV. [OpenAI Codex](https://openai.com/codex/) hat bei der Entwicklung und Dokumentation mitgearbeitet.
