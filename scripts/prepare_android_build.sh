#!/usr/bin/env bash
set -euo pipefail

ENGINE_DIR="third_party/pr/android"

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
