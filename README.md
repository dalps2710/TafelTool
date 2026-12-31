# TafelTool

Native Android-App für digitale Tafeln: Zirkel, Geodreieck und Lineal zum Anfassen.
Ab Android 5, ohne Internetzugriff, ohne Konto, ohne fremde Bibliotheken.

> **Vibe Coding:** Diese App ist per Vibe Coding mit [Claude](https://claude.com) von Anthropic entstanden.

## Herunterladen

**[TafelTool.apk](https://github.com/dalps2710/TafelTool/releases/latest/download/TafelTool.apk)**
(immer die neueste Version) · [alle Versionen](https://github.com/dalps2710/TafelTool/releases)

## APK bauen (Android Studio, Windows und macOS)

1. ZIP entpacken, in Android Studio über **Open** den Ordner `TafelTool` öffnen.
2. Warten, bis die Synchronisierung fertig ist (lädt beim ersten Mal Bauteile von Google).
3. Im Menü **Build** den Punkt zum Erzeugen der APK wählen.
4. Die Datei liegt unter `app/build/outputs/apk/debug/app-debug.apk`.

Im Terminal geht es auch: Windows `gradlew.bat assembleRelease`, macOS `sh ./gradlew assembleRelease`.

Ohne Android Studio: Projekt in ein GitHub-Repository laden (ohne Schlüssel, siehe unten). Der Ablauf
„APK bauen“ startet von selbst, die APK hängt danach am Lauf unter **Actions**.

## Installieren

APK per USB-Stick auf die Tafel bringen und im Dateimanager antippen. Android fragt
nach der Erlaubnis für Apps aus dieser Quelle.

## Neue Version einspielen

Inhalt der neuen ZIP über den alten Ordner kopieren und Dateien ersetzen lassen, den
alten Ordner nicht löschen. So bleibt `local.properties` mit dem SDK-Pfad erhalten.

## Wo liegt was

- Sichern als Bild: `Bilder/TafelTool`, als PDF: `Downloads/TafelTool`
- Benannte Tafelbilder und eingefügte Bilder liegen im privaten Speicher der App.
  Beim Deinstallieren gehen sie verloren.

## Schlüssel

Signiert wird mit `app/tafeltool.jks`. Schlüssel und Passwort sind nicht im Repository, das
Passwort steht lokal in `schluessel.properties` neben `settings.gradle`:

    passwort=...

Beides sicher aufheben und nie veröffentlichen: Nur mit demselben Schlüssel lässt sich eine
neue Version über die alte installieren. Ohne Schlüssel entsteht `app-release-unsigned.apk`,
zum Ausprobieren reicht dann `assembleDebug`.

Damit GitHub signieren kann, im Repository unter **Settings > Secrets and variables > Actions**
zwei Secrets anlegen:

- `SCHLUESSEL_PASSWORT`: das Passwort
- `SCHLUESSEL_BASE64`: der Schlüssel als Text. Der Befehl legt ihn in die Zwischenablage.
  - Windows (PowerShell): `[Convert]::ToBase64String([IO.File]::ReadAllBytes("$PWD\app\tafeltool.jks")) | Set-Clipboard`
  - macOS (Terminal): `base64 -i app/tafeltool.jks | pbcopy`

## Lizenz

[MIT](LICENSE): Der Code darf frei verwendet, verändert und weitergegeben werden, solange der
Lizenztext dabeibleibt. Ohne Gewähr.
