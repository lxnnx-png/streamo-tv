#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p /workspace/toolchains/downloads

# Pin the tools; verify vendor-published digests before extraction.
python - <<'PY'
import hashlib,pathlib,subprocess,urllib.request,zipfile
root=pathlib.Path('/workspace/toolchains'); downloads=root/'downloads'
items=[
 ('jdk-21.0.8+9','https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.8%2B9/OpenJDK21U-jdk_x64_linux_hotspot_21.0.8_9.tar.gz','OpenJDK21U-jdk_x64_linux_hotspot_21.0.8_9.tar.gz','sha256','f2dc5418092c43003db8f9005c4a286e1c0104fea96ccdd49e8ebd037cac9219'),
 ('gradle-8.13','https://downloads.gradle.org/distributions/gradle-8.13-bin.zip','gradle.zip','sha256','20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78'),
 ('android-sdk/cmdline-tools/19.0','https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip','cmdline19.zip','sha1','5fdcc763663eefb86a5b8879697aa6088b041e70')]
for target,url,name,algorithm,expected in items:
 if (root/target).is_dir(): continue
 p=downloads/name
 if not p.exists(): urllib.request.urlretrieve(url,p)
 assert hashlib.file_digest(p.open('rb'),algorithm).hexdigest()==expected, 'Checksum mismatch: '+name
 if name.endswith('.tar.gz'): subprocess.run(['tar','-xzf',str(p),'-C',str(root)],check=True)
 else:
  base=root if name=='gradle.zip' else root/'android-sdk/cmdline-tools'
  base.mkdir(parents=True,exist_ok=True)
  with zipfile.ZipFile(p) as z:
   z.extractall(base)
   for item in z.infolist():
    mode=item.external_attr>>16
    if mode: (base/item.filename).chmod(mode & 0o777)
  if name=='cmdline19.zip': (base/'cmdline-tools').rename(base/'19.0')
PY
source scripts/cloud-env.sh
tv_sdk_options=()
if [[ -n "${HTTPS_PROXY:-}" ]]; then
    read -r tv_proxy_host tv_proxy_port < <(python - <<'PY'
import os,urllib.parse
u=urllib.parse.urlsplit(os.environ['HTTPS_PROXY']); print(u.hostname,u.port or 80)
PY
)
    tv_sdk_options=(--proxy=http "--proxy_host=$tv_proxy_host" "--proxy_port=$tv_proxy_port")
fi
tv_answers="$(mktemp)"
trap 'rm -f "$tv_answers"' EXIT
python -c 'print("y\n" * 150)' > "$tv_answers"
"$ANDROID_HOME/cmdline-tools/19.0/bin/sdkmanager" --sdk_root="$ANDROID_HOME" "${tv_sdk_options[@]}" --licenses < "$tv_answers"
"$ANDROID_HOME/cmdline-tools/19.0/bin/sdkmanager" --sdk_root="$ANDROID_HOME" "${tv_sdk_options[@]}" \
    'platforms;android-35' 'build-tools;35.0.0' 'platform-tools'
./gradlew --no-daemon --console=plain assembleDebug testDebugUnitTest lintDebug
