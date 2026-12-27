#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
#
# 0.3.4: screenshot Robolectric (schermata principale, menu, impostazioni, licenza; giorno e notte) a 1920×720.
# Serve Java 17+, Maven (scarica Robolectric e JUnit) e gli strumenti di build.sh in tools/. Nessuna chiave: le classi
# delle chiavi sono vuote. Le immagini escono in build/screenshot/.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
T="$ROOT/tools"
R="$ROOT/build/robo"
rm -rf "$R" && mkdir -p "$R/res" "$R/gen/com/mg4/browser" "$R/classes" "$R/jars" "$R/assets/licenses"
source "$ROOT/version.properties"

echo "==> testi, licenze e risorse (come build.sh)"
python3 "$T/i18n.py" > /dev/null
cp "$ROOT/LICENSE" "$R/assets/LICENSE"
cp "$ROOT"/licenses/*.txt "$R/assets/licenses/"
"$T/aapt2" compile --dir "$ROOT/app/res" -o "$R/res/compiled.zip"
"$T/aapt2" link -I "$T/android.jar" --manifest "$ROOT/app/AndroidManifest.xml" -A "$R/assets" \
  --min-sdk-version 26 --target-sdk-version 28 --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" \
  --java "$R/gen" -o "$R/resources.ap_" "$R/res/compiled.zip"
G="$R/gen/com/mg4/browser"
printf 'package com.mg4.browser;\nfinal class AppKey { static String get() { return ""; } }\n' > "$G/AppKey.java"
printf 'package com.mg4.browser;\nfinal class LogConfig { static String token() { return ""; } static String relay() { return ""; } }\n' > "$G/LogConfig.java"
printf 'package com.mg4.browser;\nfinal class BuildInfo { static final String VERSION = "%s"; static final int CODE = %s; }\n' "$VERSION_NAME" "$VERSION_CODE" > "$G/BuildInfo.java"

echo "==> Robolectric e JUnit (Maven)"
(cd "$T/robolectric" && mvn -q dependency:build-classpath -Dmdep.outputFile="$R/cp.txt" 2>&1 | grep -v 'Picked up' || true)
CP=""
for f in $(tr ':' ' ' < "$R/cp.txt"); do
  if [[ "$f" == *.aar ]]; then   # dalle .aar serve solo classes.jar
    n="$R/jars/$(basename "$f" .aar).jar"; unzip -q -p "$f" classes.jar > "$n"; f="$n"
  fi
  CP="$CP:$f"
done
# Android 9 per Robolectric: lo scarica Maven (resta nella cache ~/.m2), poi Robolectric lavora offline
# (Android 15: la grafica nativa di Robolectric, che serve per le foto, non gira su Android 9)
for ALL in org.robolectric:android-all-instrumented:15-robolectric-12650502-i7; do
  (cd "$T/robolectric" && mvn -q dependency:copy -Dartifact="$ALL" -DoutputDirectory="$R/android-all" 2>&1 | grep -v 'Picked up' || true)
done
LIBS="$T/androidx-webkit.jar:$T/androidx-core-util.jar:$T/androidx-annotation.jar"
mkdir -p "$R/cfg/com/android/tools"
cat > "$R/cfg/com/android/tools/test_config.properties" <<CFG
android_merged_manifest=$ROOT/app/AndroidManifest.xml
android_resource_apk=$R/resources.ap_
android_merged_assets=$R/assets
android_custom_package=com.mg4.browser
CFG

echo "==> compilazione"
find "$ROOT/app/java" "$R/gen" -name '*.java' > "$R/src.txt"
ls "$T"/robolectric/src/*.java >> "$R/src.txt"
javac -encoding UTF-8 -nowarn -d "$R/classes" -cp "$T/android.jar:$LIBS$CP" @"$R/src.txt" 2>&1 | grep -v -E 'Picked up|^Note:' || true

echo "==> screenshot"
java -Dmg4.out="$ROOT/build/screenshot" -Drobolectric.offline=true -Drobolectric.dependency.dir="$R/android-all" -Dstdout.encoding=UTF-8 -Drobolectric.logging=stdout \
  -cp "$R/cfg:$R/classes:$LIBS$CP:$T/android.jar" org.junit.runner.JUnitCore com.mg4.browser.Schermate com.mg4.browser.Readme 2>&1 | grep -v 'Picked up'
