#!/bin/sh
# Legt den Signaturschlüssel aus den GitHub-Secrets ab und prüft ihn. Gibt keine Geheimnisse aus.
ziel=app/tafeltool.jks
halt() {
    echo "::error::$1"
    rm -f "$ziel"
    exit 1
}

if [ -z "$SCHLUESSEL_BASE64" ] && [ -z "$SCHLUESSEL_PASSWORT" ]; then
    echo "::warning::Keine Secrets angelegt, die APK wird nicht signiert."
    exit 0
fi
[ -n "$SCHLUESSEL_BASE64" ] || halt "Secret SCHLUESSEL_BASE64 fehlt."
[ -n "$SCHLUESSEL_PASSWORT" ] || halt "Secret SCHLUESSEL_PASSWORT fehlt."

printf '%s' "$SCHLUESSEL_BASE64" | tr -d ' \r\n' | base64 --decode > "$ziel" 2>/dev/null ||
    halt "SCHLUESSEL_BASE64 ist kein gültiger Base64-Text. Bitte neu kopieren und einfügen."
# Ohne Passwort lässt sich der Inhalt auflisten, wenn die Datei selbst vollständig ist
echo | keytool -list -alias tafeltool -keystore "$ziel" > /dev/null 2>&1 ||
    halt "SCHLUESSEL_BASE64 enthält keinen vollständigen Schlüssel. Bitte neu kopieren und einfügen."

case "$SCHLUESSEL_PASSWORT" in
    passwort*=*) halt "SCHLUESSEL_PASSWORT darf nur das Passwort enthalten, ohne »passwort=« davor." ;;
esac
P=$(printf '%s' "$SCHLUESSEL_PASSWORT" | tr -d '\r\n' | sed 's/^[[:space:]]*//;s/[[:space:]]*$//')
export P
keytool -list -alias tafeltool -keystore "$ziel" -storepass:env P > /dev/null 2>&1 ||
    halt "Der Schlüssel ist lesbar, aber SCHLUESSEL_PASSWORT passt nicht dazu."
echo "Schlüssel und Passwort passen zusammen."
