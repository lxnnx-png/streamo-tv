#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ -d /workspace/toolchains/jdk-21.0.8+9 ]]; then source scripts/cloud-env.sh; fi
tv_serial="${TV_EMULATOR_SERIAL:-emulator-5554}"
if [[ "$tv_serial" != emulator-* ]]; then
    echo 'This test resets app preferences. Select a disposable Android TV emulator, not a physical device.' >&2
    exit 1
fi
./gradlew --no-daemon --console=plain assembleDebug assembleDebugAndroidTest
for tv_package in de.stotv.app.diagnose.test de.stotv.app.diagnose; do
    # This explicitly disposable emulator may contain the release with another signing key.
    if adb -s "$tv_serial" shell pm path "$tv_package" | rg -q '^package:'; then
        adb -s "$tv_serial" uninstall "$tv_package"
    fi
done
adb -s "$tv_serial" install -r app/build/outputs/apk/debug/app-debug.apk
adb -s "$tv_serial" install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
tv_result="$(mktemp)"
trap 'rm -f "$tv_result"' EXIT
adb -s "$tv_serial" shell am instrument -w -r \
    de.stotv.app.diagnose.test/de.stotv.app.TvSmokeInstrumentation | tee "$tv_result"
if ! rg -q '^INSTRUMENTATION_CODE: -1' "$tv_result" \
    || ! rg -q 'suite_complete=tv-navigation-video-1.1' "$tv_result" \
    || ! rg -q 'PASS: [0-9]+ native assertions' "$tv_result"; then
    echo 'Native TV smoke test failed or did not execute all assertions.' >&2
    exit 1
fi
