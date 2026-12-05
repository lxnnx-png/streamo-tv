#!/usr/bin/env bash
# Source from any directory. All writable caches stay outside the source checkout.
export JAVA_HOME='/workspace/toolchains/jdk-21.0.8+9'
export ANDROID_HOME=/workspace/toolchains/android-sdk
export ANDROID_USER_HOME=/workspace/toolchains/android-user
export GRADLE_USER_HOME=/workspace/toolchains/gradle-user
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"
mkdir -p "$ANDROID_USER_HOME" "$GRADLE_USER_HOME" /workspace/toolchains/java-user

# Preserve TLS verification using the environment's trusted CA certificates.
export GRADLE_OPTS="${GRADLE_OPTS:-} -Duser.home=/workspace/toolchains/java-user"
if [[ -f /etc/ssl/certs/java/cacerts ]]; then
    export GRADLE_OPTS="$GRADLE_OPTS -Djavax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts"
    export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -Djavax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts"
fi
# Java/Gradle do not automatically use HTTPS_PROXY. Never copy proxy credentials.
if [[ -n "${HTTPS_PROXY:-}" ]]; then
    tv_proxy_options="$(python - <<'PY'
import os,urllib.parse
u=urllib.parse.urlsplit(os.environ['HTTPS_PROXY'])
if u.hostname:
 print('-Dhttps.proxyHost=%s -Dhttps.proxyPort=%d -Dhttp.proxyHost=%s -Dhttp.proxyPort=%d' % (u.hostname,u.port or 80,u.hostname,u.port or 80))
PY
)"
    export GRADLE_OPTS="$GRADLE_OPTS $tv_proxy_options"
    unset tv_proxy_options
fi
