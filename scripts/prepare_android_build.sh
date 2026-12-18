#!/usr/bin/env bash
set -euo pipefail

ENGINE_DIR="third_party/pr/android"

# Keep app, PRoot, and terminal library on API 37. The SDK platform package
# installed by CI is android-37.2, which is the API 37 platform revision.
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
