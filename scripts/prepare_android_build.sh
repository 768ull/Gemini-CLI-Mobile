#!/usr/bin/env bash
set -euo pipefail

ENGINE_DIR="third_party/pr/android"

# Kotlin Gradle Plugin 2.5.0 supports Gradle through 9.8.1.
# Pin the PRoot wrapper to the matching upstream binary distribution.
WRAPPER_PROPS="$ENGINE_DIR/gradle/wrapper/gradle-wrapper.properties"
if [[ -f "$WRAPPER_PROPS" ]]; then
  sed -i 's/gradle-9\.8\.2-bin\.zip/gradle-9.8.1-bin.zip/' "$WRAPPER_PROPS"
  sed -i 's/^distributionSha256Sum=.*/distributionSha256Sum=dce76f55f8e251a3a1f130eb120f30b3d271de2b76c9b0729d316b5a1b6dc01f/' "$WRAPPER_PROPS"
  grep -q 'gradle-9\.8\.1-bin\.zip' "$WRAPPER_PROPS"
  grep -q 'distributionSha256Sum=dce76f55f8e251a3a1f130eb120f30b3d271de2b76c9b0729d316b5a1b6dc01f' "$WRAPPER_PROPS"
else
  echo "Gradle wrapper properties não encontrados: $WRAPPER_PROPS" >&2
  exit 1
fi

# Keep the app, PRoot, and terminal library aligned with API 37.
# CI installs the Android SDK platform package android-37.2.
for module in proot-engine session-core termlib; do
  gradle_file="$ENGINE_DIR/$module/build.gradle.kts"
  if [[ ! -f "$gradle_file" ]]; then
    echo "Arquivo upstream não encontrado: $gradle_file" >&2
    exit 1
  fi
  sed -i 's/compileSdk = 36/compileSdk = 37/' "$gradle_file"
  if ! grep -Eq 'compileSdk = 37' "$gradle_file"; then
    echo "Não foi possível alinhar compileSdk 37 em $gradle_file" >&2
    exit 1
  fi
done

echo "Módulos PRoot e terminal alinhados com Android API 37."
