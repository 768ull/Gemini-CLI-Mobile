#!/usr/bin/env bash
set -euo pipefail

export DEBIAN_FRONTEND=noninteractive

echo "== Atualizando os pacotes Debian =="
apt-get update
apt-get install -y --no-install-recommends ca-certificates curl bash xz-utils tar gnupg

echo "== Verificando Node.js =="
needs_node=1
if command -v node >/dev/null 2>&1; then
  node_major="$(node -p 'Number(process.versions.node.split(".")[0])')"
  if [ "$node_major" -ge 20 ]; then
    needs_node=0
  fi
fi

if [ "$needs_node" -eq 1 ]; then
  echo "== Instalando Node.js 22 LTS =="
  curl -fsSL https://deb.nodesource.com/setup_22.x -o /tmp/nodesource_setup.sh
  bash /tmp/nodesource_setup.sh
  apt-get install -y nodejs
fi

node --version
npm --version

if command -v gemini >/dev/null 2>&1; then
  echo "== Gemini CLI já está instalado =="
else
  echo "== Instalando Gemini CLI oficial =="
  npm install --global @google/gemini-cli
fi

if command -v gemini-api >/dev/null 2>&1; then
  echo "== Gemini API CLI já está instalado =="
else
  echo "== Instalando Gemini API CLI Linux ARM64 =="
  curl -fsSL https://raw.githubusercontent.com/google-gemini/gemini-api-cli/main/scripts/install.sh \
    -o /tmp/gemini-api-install.sh
  GEMINI_INSTALL_DIR=/usr/local/bin bash /tmp/gemini-api-install.sh
  rm -f /tmp/gemini-api-install.sh
fi
rm -f /tmp/nodesource_setup.sh

echo "== Verificando as duas ferramentas =="
gemini --version
gemini-api version

echo "Instalação finalizada. Os botões do aplicativo já podem abrir cada ferramenta automaticamente."
