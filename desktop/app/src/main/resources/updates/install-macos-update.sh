#!/bin/sh
set -eu
parent=$1
image=$2
app=$3
next="$app.update"
previous="$app.previous"
lock="$app.lock"
shlock -f "$lock" -p $$ || exit 75
installed=$(ls -di "$app")
mount=$(mktemp -d)

finish() {
    status=$?
    hdiutil detach "$mount" -force -quiet || true
    if [ ! -d "$app" ] && [ -d "$previous" ]; then mv "$previous" "$app"; fi
    rm -rf "$next" "$previous" "$lock"
    open "$app"
    [ "$status" -eq 0 ] || open "$image"
}
trap finish EXIT

while kill -0 "$parent" 2>/dev/null; do sleep 0.2; done
printf 'Y\n' | PAGER='cat' hdiutil attach "$image" -nobrowse -readonly -mountpoint "$mount" >/dev/null
rm -rf "$next"
ditto "$mount/Levyra.app" "$next"
codesign --verify --deep --strict "$next"
running=$(printf '%s' "$app/Contents/MacOS/" | sed 's/[][\.*^$(){}+?|]/\\&/g')
while pgrep -f "$running" >/dev/null; do sleep 0.5; done
[ "$(ls -di "$app")" = "$installed" ] || exit 0
rm -rf "$previous"
mv "$app" "$previous"
mv "$next" "$app"
echo "Installed $image"
