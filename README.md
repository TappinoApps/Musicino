# Musicino

Klavier-App für Kinder und Eltern auf Android: frei spielen, Lieder lernen und mit Musik-Spielen das Gehör üben. Tasto, der Pinguin am Klavier, begleitet durch die App.

Geschrieben in Kotlin, direkt auf dem Android-Framework und ohne fremde Bibliotheken. Aussehen und Aufbau stammen von [Findino](https://github.com/TappinoApps/Findino). Alle Klänge berechnet die App selbst, sie braucht keine Aufnahmen und kein Internet.

![Freies Spiel mit Feuerwerk](docs/screenshots/play.jpg)

| | |
| --- | --- |
| ![Menü mit Tasto und den Altersstufen](docs/screenshots/menu.jpg) | ![Lied «Funkel, funkel, kleiner Stern»](docs/screenshots/song.jpg) |
| Menü: Altersstufe, freies Spiel, Lieder und Spiele | Lieder lernen: die Noten fallen auf ihre Tasten |
| ![Spiel «Noten lesen»](docs/screenshots/quiz.jpg) | ![Pinguin-Tanz](docs/screenshots/dance.jpg) |
| Musik-Spiel «Noten lesen» | Pinguin-Tanz: jede Taste hat ihren Pinguin |

## Was drin ist

- **Klavier** für viele Finger zugleich, auch zum Darüberstreichen. Vier Altersstufen mit 8, 10, 15 oder 22 weissen Tasten; jeder Ton hat seine Farbe
- **12 Instrumente:** Klavier, Spieldose, Xylofon, Gitarre, Geige, Flöte, Trompete, Akkordeon, Orgel, Weltraum, Katzenchor und Trommeln. Tasto erzählt zu jedem etwas
- **6 Bilder, die zur Musik tanzen:** Blasen, Feuerwerk, Klangwelle, Blumen, Pinguin-Tanz und Notenblatt
- **Deutsch und brasilianisches Portugiesisch:** Die App folgt der Sprache des Handys, oder die Eltern wählen sie
- **19 Lieder** je Sprache, mit Text zum Mitsingen, in drei Arten: Zuhören, Mitspielen (das Lied wartet auf die richtige Taste) und Im Takt; dazu drei Tempi
- **4 Musik-Spiele:** Finde die Taste, Echo-Spiel, Hoch oder tief?, Noten lesen
- Aufnehmen und wieder abspielen, Sterne und Sticker-Album
- **Elternbereich** hinter einer Rechenaufgabe: Vorlesen, Tonnamen (C D E … H, C D E … B, Do Re Mi), bunte Tasten, Instrumente auf Französisch oder Englisch, Farben, Spielzeit pro Tag

## Bauen

Nötig sind JDK 17 und das Android SDK (Plattform 36). Die App läuft ab Android 10 (API 29).

```bash
export ANDROID_HOME=/pfad/zu/Android/Sdk
./gradlew testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Die Tests prüfen, dass alle Instrumente richtig gestimmt sind, Schleifen nicht knacken, die Takte der Lieder aufgehen und jede Note ihre Silbe hat. `./gradlew testDebugUnitTest -Pwav=/ordner` schreibt von jedem Instrument eine Tonleiter als WAV in einen Ordner, der schon da ist.

## Aufbau

Alles liegt in `app/src/main/java/ch/musicino/app/`.

| Datei | Inhalt |
| --- | --- |
| `Synth.kt` | Berechnet die Klänge und mischt sie (ohne Android) |
| `Music.kt` | Lieder, Tastatur, Tonnamen und die Regeln beim Üben (ohne Android) |
| `Lang.kt` | Die Sprachen: `tr("Deutsch", "Português")` und `Text` (ohne Android) |
| `Instruments.kt` | Die Instrumente und was Tasto erzählt |
| `Engine.kt` | Tonausgabe mit kurzer Verzögerung |
| `PianoView.kt` | Die Tasten |
| `StageView.kt`, `Visuals.kt` | Die Bühne: fallende Noten und die tanzenden Bilder |
| `MainActivity.kt` | Menü |
| `PianoScreen.kt` | Gemeinsames aller Seiten mit Klavier |
| `PlayActivity.kt`, `SongActivity.kt`, `QuizActivity.kt` | Freies Spiel, Lieder, Musik-Spiele |
| `Screens.kt`, `Comic.kt`, `Svg.kt` | Fenster, Comic-Look und Zeichnen (aus Findino) |
| `Art.kt` | Tasto, Instrumente, Liedbilder, Sticker |
| `Store.kt`, `Voice.kt` | Was die App sich merkt; Tastos Stimme (Sprachausgabe von Android) |

Ein neues Lied ist ein Eintrag in `GERMAN` oder `BRAZILIAN` von `Songs` in `Music.kt`: Noten wie `G:2` (Ton und Länge in Schlägen), Silben im Text, und ein Bild in `songArt` in `Art.kt`.

## Google Play

Für ein signiertes App-Bundle `keystore.properties` aus `keystore.properties.example` ausfüllen und `./gradlew bundleRelease` starten. Für jeden Upload `versionCode` in `app/build.gradle.kts` erhöhen.

Texte, Symbol, Vorstellungsgrafik und Screenshots liegen in `docs/store`. Der Workflow «Store-Bilder» (`tools/storebilder.py`) macht die Screenshots aus dem Release-Build, `tools/storegrafik.py` Symbol und Grafik.
