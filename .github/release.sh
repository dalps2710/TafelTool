#!/bin/sh
# Veröffentlicht die signierte APK als Release, wenn es zur Versionsnummer noch keines gibt.
# Aufruf: sh .github/release.sh ORDNER_MIT_APK
zert=aa5a51ba2febbe0c30413a2a79efda7b8ce3d8a28a0a2ede72523c70c463fb7c
halt() {
    echo "::error::$1"
    exit 1
}

version=$(sed -n 's/^ *versionName "\(.*\)".*/\1/p' app/build.gradle)
[ -n "$version" ] || halt "In app/build.gradle steht kein versionName."
if [ ! -f "$1/app-release.apk" ]; then
    echo "::warning::Keine signierte APK, daher kein Release."
    exit 0
fi
if gh release view "v$version" > /dev/null 2>&1; then
    echo "::notice::Release v$version gibt es schon. Für ein neues versionCode und versionName erhöhen."
    exit 0
fi

# Nur mit dem bekannten Schlüssel lässt sich die App über die alte installieren
signer=$(ls -d "$ANDROID_HOME"/build-tools/*/apksigner | sort -V | tail -1)
"$signer" verify --print-certs "$1/app-release.apk" 2> /dev/null | grep -q "SHA-256 digest: $zert" ||
    halt "Die APK ist nicht mit dem bekannten Schlüssel signiert. Kein Release."

cp "$1/app-release.apk" TafelTool.apk
{
    awk -v v="## $version" '$0 == v {an = 1; next} /^## / {an = 0} an' NEUES.md
    echo
    echo "**Installieren:** \`TafelTool.apk\` herunterladen, auf die Tafel bringen und im Dateimanager antippen."
} > notizen.md
gh release create "v$version" TafelTool.apk --target "$GITHUB_SHA" --title "TafelTool $version" --notes-file notizen.md ||
    halt "Das Release konnte nicht angelegt werden."
