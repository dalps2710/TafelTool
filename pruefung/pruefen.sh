#!/bin/sh
# Prüft die Tafel ohne Android: Java2D ersetzt android.graphics, Berührungen werden simuliert.
# Braucht ein JDK ab Version 11. Vorschaubilder landen in pruefung/bilder.
cd "$(dirname "$0")" || exit 1
S=../app/src/main/java/de/tafeltool
rm -rf out typen; mkdir -p out typen bilder
javac -Xlint:-options --release 8 -encoding UTF-8 -d typen $(find stubs -name '*.java') $S/*.java || exit 1
javac -Xlint:-options --release 8 -encoding UTF-8 -d out $S/El.java $S/Snap.java $S/Inst.java $S/Zirkel.java $S/Ui.java $S/Board.java $S/Library.java -sourcepath . || exit 1
javac -encoding UTF-8 -cp out -d out -sourcepath . de/tafeltool/Test.java || exit 1
java -Djava.awt.headless=true -cp out de.tafeltool.Test
