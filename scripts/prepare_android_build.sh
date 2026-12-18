#!/usr/bin/env bash
set -euo pipefail

ENGINE_DIR="third_party/pr/android"

for module in proot-engine session-core termlib; do
  gradle_file="$ENGINE_DIR/$module/build.gradle.kts"
  if [[ ! -f "$gradle_file" ]]; then
    echo "Arquivo upstream não encontrado: $gradle_file" >&2
    exit 1
  fi
  sed -i 's/compileSdk = 37/compileSdk = 36/' "$gradle_file"
  if ! grep -Eq 'compileSdk = 36' "$gradle_file"; then
    echo "Não foi possível aplicar compileSdk 36 em $gradle_file" >&2
    exit 1
  fi
done

echo "Módulos PRoot configurados para Android SDK 36 estável."
