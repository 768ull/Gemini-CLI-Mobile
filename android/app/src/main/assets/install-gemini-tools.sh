#!/usr/bin/env bash
set -euo pipefail

export DEBIAN_FRONTEND=noninteractive

report_progress() {
  printf "\\n__GEMINI_INSTALL_PROGRESS__|%s|%s|%s\\n" "$1" "$2" "$3"
}

echo "== Atualizando os pacotes Debian =="
report_progress 23 base "Atualizando a lista de pacotes Debian"
apt-get update
report_progress 28 base "Lista de pacotes atualizada; instalando ferramentas Linux"
apt-get install -y --no-install-recommends ca-certificates curl wget bash xz-utils tar gnupg git openssh-client build-essential cmake pkg-config python3 python3-venv
report_progress 35 base "Pacotes base prontos; preparando Node.js 22 e npm"

echo "== Verificando Node.js =="
needs_node=1
if command -v node >/dev/null 2>&1; then
  node_major="$(node -p 'Number(process.versions.node.split(".")[0])')"
  if [ "$node_major" -ge 20 ]; then
    needs_node=0
  fi
fi

if [ "$needs_node" -eq 1 ]; then
  report_progress 40 node "Baixando e configurando o repositório Node.js 22"
  echo "== Instalando Node.js 22 LTS =="
  curl -fsSL https://deb.nodesource.com/setup_22.x -o /tmp/nodesource_setup.sh
  bash /tmp/nodesource_setup.sh
  apt-get install -y nodejs
fi

node --version
npm --version
report_progress 50 node "Node.js pronto; preparando GitHub CLI"

echo "== Instalando GitHub CLI oficial, se necessário =="
if ! command -v gh >/dev/null 2>&1; then
  report_progress 55 github_cli "Baixando chave e repositório oficial do GitHub CLI"
  install -m 0755 -d /etc/apt/keyrings
  curl -fsSL https://cli.github.com/packages/githubcli-archive-keyring.gpg -o /etc/apt/keyrings/githubcli-archive-keyring.gpg
  chmod go+r /etc/apt/keyrings/githubcli-archive-keyring.gpg
  printf "deb [arch=%s signed-by=/etc/apt/keyrings/githubcli-archive-keyring.gpg] https://cli.github.com/packages stable main\\n" "$(dpkg --print-architecture)" > /etc/apt/sources.list.d/github-cli.list
  apt-get update
  apt-get install -y --no-install-recommends gh
else
  echo "== GitHub CLI já está instalado =="
fi
report_progress 65 github_cli "GitHub CLI pronto; preparando Gemini CLI"

if command -v gemini >/dev/null 2>&1; then
  echo "== Gemini CLI já está instalado =="
else
  report_progress 70 gemini_cli "Baixando e instalando o pacote oficial Gemini CLI"
  echo "== Instalando Gemini CLI oficial =="
  npm install --global @google/gemini-cli
fi
report_progress 80 gemini_cli "Gemini CLI pronto; preparando Gemini API CLI"

if command -v gemini-api >/dev/null 2>&1; then
  echo "== Gemini API CLI já está instalado =="
else
  report_progress 85 gemini_api "Baixando e instalando Gemini API CLI para ARM64"
  echo "== Instalando Gemini API CLI Linux ARM64 =="
  curl -fsSL https://raw.githubusercontent.com/google-gemini/gemini-api-cli/main/scripts/install.sh \
    -o /tmp/gemini-api-install.sh
  GEMINI_INSTALL_DIR=/usr/local/bin bash /tmp/gemini-api-install.sh
  rm -f /tmp/gemini-api-install.sh
fi
report_progress 94 gemini_api "Gemini API CLI pronto; executando verificação final"
rm -f /tmp/nodesource_setup.sh

echo "== Verificando as ferramentas de IA e programação =="
gemini --version
gemini-api version
git --version
gh --version
python3 --version
cmake --version | head -n 1

echo "Ambiente pronto: Gemini, Git, GitHub CLI e ferramentas de programação."
report_progress 100 verify "Verificação final concluída; todos os componentes estão prontos"
