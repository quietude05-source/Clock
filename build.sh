#!/bin/sh
# Builds out/Clock.apk (for Galaxy Store). "EDITION=github sh build.sh" builds out/github/Clock-GitHub.apk
# with the in-app update button. Needs: aapt apksigner zipalign dalvik-exchange android-sdk-platform-23 android-framework-res
set -e
cd "$(dirname "$0")"
JAR=/usr/lib/android-sdk/platforms/android-23/android.jar
RES=/usr/share/android-framework-res/framework-res.apk
mkdir -p build out
B=$(mktemp -d build/run.XXXXXX)
mkdir -p "$B/gen" "$B/classes" "$B/dex"
MANIFEST=AndroidManifest.xml ASSETS=assets EXTRA=src-store OUT=out/Clock.apk CODE=4 NAME=1.3
if [ "$EDITION" = github ]; then
  MANIFEST="$B/AndroidManifest.xml" ASSETS="$B/assets" EXTRA=src-github OUT=out/github/Clock-GitHub.apk CODE=10 NAME=1.9
  mkdir -p out/github
  sed 's|<uses-permission android:name="android.permission.VIBRATE" />|&\n    <uses-permission android:name="android.permission.INTERNET" />|' AndroidManifest.xml > "$MANIFEST"
  cp -r assets "$ASSETS"
  cp github/update.js "$ASSETS/update.js"
  printf '\n<script src="update.js"></script>\n' >> "$ASSETS/index.html"
fi
aapt2 compile --dir res -o "$B/res.zip"
aapt2 link -o "$B/base.apk" -I "$RES" --manifest "$MANIFEST" --java "$B/gen" -A "$ASSETS" \
  --min-sdk-version 26 --target-sdk-version 34 --version-code $CODE --version-name $NAME "$B/res.zip"
javac -nowarn -source 8 -target 8 -bootclasspath "$JAR" -classpath "$JAR" -d "$B/classes" \
  $(find src "$EXTRA" "$B/gen" -name '*.java')
dalvik-exchange --dex --min-sdk-version=26 --output="$B/dex/classes.dex" "$B/classes"
cp "$B/base.apk" "$B/unsigned.apk"
(cd "$B/dex" && zip -q ../unsigned.apk classes.dex)
zipalign -f -p 4 "$B/unsigned.apk" "$B/aligned.apk"
apksigner sign --key keys/key.pk8 --cert keys/cert.pem --out "$OUT" "$B/aligned.apk"
apksigner verify --min-sdk-version 26 "$OUT"
echo "built $OUT"
if [ "$EDITION" = github ]; then   # what the "Publish update" action releases
  mkdir -p release; cp "$OUT" release/Clock-GitHub.apk; echo "$NAME" > release/version.txt
fi
