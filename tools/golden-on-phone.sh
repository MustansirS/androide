#!/bin/bash
# Checks that the core module decides the same on a phone or emulator as on the Mac: tools/golden-on-phone.sh SERIAL...
# Android has its own version of Java, whose text handling differs in places.
set -euo pipefail
cd "$(dirname "$0")/.."
sdk="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
./gradlew -q :core:jar :core:testClasses
kotlin=$(sed -n 's/.*kotlin.jvm") version "\(.*\)" apply.*/\1/p' build.gradle.kts)
libraries=$(find ~/.gradle/caches/modules-2 -name "kotlin-stdlib-$kotlin.jar" -o -name 'kotlinx-serialization-core-jvm-1.13.0.jar' -o -name 'kotlinx-serialization-json-jvm-1.13.0.jar' | grep -v sources)
"$JAVA_HOME/bin/jar" cf "$work/tests.jar" -C core/build/classes/kotlin/test .
"$sdk/build-tools/37.0.0/d8" --min-api 29 --output "$work" core/build/libs/core.jar "$work/tests.jar" $libraries
cp core/build/libs/core.jar "$work/golden.jar"
(cd "$work" && zip -qj golden.jar classes*.dex)
for phone in "$@"; do (
    adb="$sdk/platform-tools/adb -s $phone"
    $adb push "$work/golden.jar" /data/local/tmp/golden.jar >/dev/null 2>&1
    $adb shell 'CLASSPATH=/data/local/tmp/golden.jar app_process /system/bin com.frenchgate.core.GoldenTest; rm /data/local/tmp/golden.jar' | tr -d '\r' > "$work/$phone.txt"
    if diff core/src/test/resources/golden.txt "$work/$phone.txt"; then echo "$phone: the same"; else echo "$phone: DIFFERENT"; fi
) & done
wait
