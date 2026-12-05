#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ -d /workspace/toolchains/jdk-21.0.8+9 ]]; then source scripts/cloud-env.sh; fi
: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK directory}"
: "${JAVA_HOME:?Set JAVA_HOME to JDK 17 or 21}"
./gradlew --no-daemon --console=plain -PstreamoLauncher -PunsignedRelease assembleRelease testReleaseUnitTest lintRelease

# Keep the private signing material outside the checkout and downloadable artifacts.
tv_signing_dir="${TV_SIGNING_DIR:-/workspace/toolchains/signing}"
tv_output_dir="${TV_OUTPUT_DIR:-/workspace/artifacts}"
mkdir -p "$tv_signing_dir" "$tv_output_dir"
chmod 700 "$tv_signing_dir"
if [[ ! -f "$tv_signing_dir/tv.jks" ]]; then
    if [[ -e "$tv_signing_dir/password" ]]; then
        echo 'Signing password exists without its keystore; restore the key or choose another TV_SIGNING_DIR.' >&2
        exit 1
    fi
    (umask 077; python -c 'import secrets; print(secrets.token_hex(32))' > "$tv_signing_dir/password")
    "$JAVA_HOME/bin/keytool" -genkeypair -noprompt -keystore "$tv_signing_dir/tv.jks" \
        -storetype PKCS12 -storepass:file "$tv_signing_dir/password" -alias stotv \
        -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=Streamo TV Local Build'
fi
tv_apksigner="$ANDROID_HOME/build-tools/35.0.0/apksigner"
tv_version="$(python - <<'PY'
import re,pathlib
print(re.search(r"versionName '([^']+)'", pathlib.Path('app/build.gradle').read_text())[1])
PY
)"
tv_apk_name="streamo-tv-$tv_version.apk"
"$tv_apksigner" sign --ks "$tv_signing_dir/tv.jks" --ks-key-alias stotv \
    --ks-pass "file:$tv_signing_dir/password" --out "$tv_output_dir/$tv_apk_name" \
    app/build/outputs/apk/release/app-release-unsigned.apk
"$tv_apksigner" verify --verbose --print-certs "$tv_output_dir/$tv_apk_name"
(cd "$tv_output_dir" && sha256sum "$tv_apk_name" > "$tv_apk_name.sha256")
echo "APK: $tv_output_dir/$tv_apk_name"
