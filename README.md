# Streamo TV

Streamo TV ist ein inoffizieller Android-WebView-Browser für Fire TV. Er bündelt S.to, Filmo und AniWorld in einer mit der Fernbedienung bedienbaren Galerie. Die Webseiten und ihre Player werden direkt von den jeweiligen Anbietern geladen.

## Aktuelle Version

[Streamo TV 1.5.1 herunterladen](downloads/streamo-tv-1.5.1.apk) · [SHA-256-Prüfsumme](downloads/streamo-tv-1.5.1.apk.sha256)

- **Anbieter** öffnet die Galerie. S.to verwendet standardmäßig die IP-Adresse `http://186.2.175.5/`. Die Adresse lässt sich im App-Menü ändern.
- Über **↓ → + Website hinzufügen** lassen sich eigene HTTPS-Adressen speichern. Bei einer eigenen ausgewählten Kachel erscheint unten **Website entfernen**.
- Ab vier Kacheln wechselt die Galerie zu einem Karussell. Mit **← / →** gleitet die nächste Kachel in die Mitte. **OK** öffnet sie.
- Mit **☰** öffnest du das graue App-Menü mit Mausmodus und Player-Vollbild. Ein langer Druck auf **OK** schaltet ebenfalls den Player-Vollbildmodus um.

## Screenshots

| Galerie | Karussell ab vier Kacheln |
| --- | --- |
| ![Streamo TV mit S.to, Filmo und AniWorld in der Galerie](docs/screenshots/galerie.png) | ![Karussell mit einer eigenen Website in der Mitte](docs/screenshots/karussell.png) |

| Website hinzufügen | App-Menü mit Mausmodus |
| --- | --- |
| ![Dialog zum Hinzufügen einer Website mit HTTPS-Adresse und optionalem Namen](docs/screenshots/website-hinzufuegen.png) | ![Graues Streamo-Menü über der Serienseite](docs/screenshots/streamo-overlay.png) |

## Installation auf dem Fire TV

Voraussetzung ist ein Fire TV mit Android-basiertem Fire OS und aktiviertem ADB-Debugging. Lade die APK herunter und bestätige beim ersten Verbinden die Abfrage auf dem Fernseher.

```sh
adb connect FIRE_TV_IP:5555
adb -s FIRE_TV_IP:5555 install -r streamo-tv-1.5.1.apk
```

In der App-Liste heißt der Eintrag **Streamo TV**. Ein Update mit `install -r` setzt dieselbe Paket-ID (`de.stotv.app.streamo`) und denselben Signierschlüssel voraus.

## Lokal bauen

Benötigt werden JDK 17 oder 21 und Android SDK Platform 35 mit Build Tools 35.0.0. Setze `JAVA_HOME` und `ANDROID_HOME` vor dem Build.

```sh
./gradlew -PstreamoLauncher assembleRelease testReleaseUnitTest lintRelease
```

Unter Windows verwende `gradlew.bat`. Das APK liegt unter `app/build/outputs/apk/release/`. Gradle verwendet dafür den lokalen Android-Debug-Schlüssel. Für eine eigene Signierung steht `scripts/build-apk.sh` zur Verfügung.

Die Wiedergabekompatibilität hängt vom Anbieter und der Fire-OS-WebView ab. Der Werbefilter blockiert bekannte Werbeanfragen sowie Pop-ups und fremde Weiterleitungen.
