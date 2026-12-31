# Stand des Projekts (Version 1.8, 31.12.2026)

TafelTool ist eine native Android-App (Java, keine Bibliotheken, ab Android 5) für
Galneo-Tafeln im Geometrieunterricht am Gymnasium. Zweck: den Umgang mit Zirkel,
Geodreieck und Lineal vorführen. Versionen bis 1.6 hatten eine andere Kennung und einen
anderen Schlüssel, sie sind für Android eine fremde App.

## Muss so bleiben

- `applicationId "de.tafeltool"` und `app/tafeltool.jks`: sonst lässt sich die App nicht
  über die alte installieren, und die Tafelbilder gehen verloren.
- Kopfzeile `TAFELTOOL 1` der Speicherdatei: ältere Tafelbilder müssen lesbar bleiben.
- Schlüssel und Passwort (`app/tafeltool.jks`, `schluessel.properties`) nie einchecken: Das
  Repository soll öffentlich werden. GitHub bekommt beides über Secrets, siehe `README.md`.
- `versionCode` bei jeder neuen Version erhöhen, dazu `versionName` und ein Abschnitt in
  `NEUES.md`. Liegt das auf `main`, legt GitHub das Release selbst an (`.github/release.sh`).

## Aufbau (app/src/main/java/de/tafeltool)

- `Board`: Bedienung, Darstellung, Seiten, Papier, Speichern. Jede Berührung hat eine eigene Aktion.
- `El`: Zeichenelemente, unveränderlich, Koordinaten in Tafel-Zentimetern.
- `Inst` Geodreieck und Lineal, `Zirkel`, `Snap` Einrasten, `Ui` Leisten und Auswahlfelder.
- `Library`: benannte Tafelbilder. `BoardView` und `MainActivity`: Anbindung an Android.

## Bauen und prüfen

- Bauen: `./gradlew assembleRelease` (AGP 8.10.1, Gradle 8.14.3, compileSdk 35, JDK 17 oder 21).
  `local.properties` mit `sdk.dir` ist nicht enthalten.
- Prüfen ohne Android: `sh pruefung/pruefen.sh`.
- Nur auf einem echten Gerät prüfbar: Dateiauswahl, Bild- und PDF-Ablage, Menüfenster,
  Handballenschutz mit echtem Stift.

## Wünsche und Entscheidungen

- Werkzeugleiste möglichst einzeilig und kompakt.
- Zirkelschenkel immer gleich lang.
- Handballenschutz ist von Anfang an an, weil der Ballen Striche auslöste.
- Das Werkzeug „Punkt“ rastet auf Karopapier auf die Schnittpunkte der Kästchen (`Board.spot`),
  außer Zeichnung oder Achsen liegen deutlich näher. Linie und Geräte rasten nicht am Raster ein.
- Funktionsgraphen, Körper und Taschenrechner sind bewusst nicht enthalten.
- Idee, noch nicht umgesetzt: fertige Konstruktionen Schritt für Schritt abspielen.
