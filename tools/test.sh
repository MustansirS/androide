#!/bin/bash
# Runs all tests: tools/test.sh [-p FOLDER] SERIAL...
# The app tests are shared between the phones or emulators given. With -p, pictures of the screens are saved in FOLDER.
# A phone's own copy of the app is replaced by the test version, but its saved progress is not touched.
set -euo pipefail
pictures=
if [ "${1:-}" = -p ]; then mkdir -p "$2"; pictures=$(cd "$2" && pwd); shift 2; fi
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
./gradlew -q :core:test :app:assembleDebug :app:assembleDebugAndroidTest
echo "Logic tests passed."
number=0
running=()
for phone in "$@"; do
    (
        adb="${ANDROID_HOME:-$HOME/Library/Android/sdk}/platform-tools/adb -s $phone"
        $adb install -r app/build/outputs/apk/debug/app-debug.apk >/dev/null
        $adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk >/dev/null
        out=$($adb shell am instrument -w -r -e numShards $# -e shardIndex $number ${pictures:+-e pictures true} com.frenchgate.app.test/androidx.test.runner.AndroidJUnitRunner)
        [ -z "$pictures" ] || $adb pull -q /sdcard/Android/data/com.frenchgate.app/files/pictures/. "$pictures" || true
        $adb uninstall com.frenchgate.app.test >/dev/null
        echo "$phone: $(grep -E '^OK|^Tests run|crashed' <<<"$out")"
        if ! grep -q '^OK' <<<"$out"; then grep -E 'INSTRUMENTATION_STATUS: (test|stack)=|^(java|kotlin|androidx).*(Error|Exception)|AppTest.kt|Reason' <<<"$out" | grep -B1 -A4 stack= ; exit 1; fi
    ) &
    running+=($!)
    number=$((number + 1))
done
failed=0
for one in ${running[@]+"${running[@]}"}; do wait "$one" || failed=1; done
exit $failed
