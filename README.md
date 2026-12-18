# Gemini CLI Mobile

Aplicativo Android nativo para executar Gemini CLI e Gemini API CLI em um ambiente Linux ARM64 integrado ao próprio app.

## Recursos

- Interface nativa em Kotlin e Jetpack Compose; não usa WebView.
- Debian ARM64 instalado no armazenamento privado do aplicativo.
- Linux sem root e sem exigir Termux.
- Gemini CLI instalado pelo pacote npm oficial @google/gemini-cli.
- Gemini API CLI instalado pelo release oficial Linux ARM64 com verificação SHA-256.
- Atalhos para abrir Gemini CLI, Gemini API CLI e um terminal Linux geral.
- Fontes dos dois CLIs fornecidos pelo usuário preservadas em submódulos dedicados dentro de third_party/.

## Como o Linux funciona

O Android já usa um kernel Linux. Um aplicativo Android comum não pode substituir o kernel ativo do telefone nem iniciar outro kernel sem root, suporte de virtualização ou uma ROM/ambiente de boot próprio.

Por isso, este projeto usa o kernel Linux do próprio Android e executa uma distribuição Debian completa em espaço de usuário por meio de PRoot. O Debian oferece bash, apt, coreutils, Node.js e os CLIs, sem tentar instalar um segundo kernel dentro do APK.

A engine Android PRoot é integrada como submódulo em third_party/pr, fixada em um commit e preservada com seus submódulos e licenças. Consulte THIRD_PARTY_NOTICES.md.

## Primeira utilização

1. Abra o app e toque em Instalar ambiente Linux. O Debian ARM64 será baixado e preparado no espaço privado do app.
2. Toque em Instalar Gemini CLI + Gemini API CLI. O instalador prepara Node.js 22, instala @google/gemini-cli e baixa o binário Linux ARM64 gemini-api.
3. Abra Gemini CLI, Gemini API CLI ou Terminal Linux.

É necessária conexão à internet e espaço livre para a distribuição Debian, Node.js e ferramentas. A primeira instalação baixa os pacotes e pode levar algum tempo, dependendo da conexão.

Para usar uma chave da Gemini API no terminal, configure-a na sessão Linux:

    export GEMINI_API_KEY="SUA_CHAVE"

Depois execute:

    gemini-api generate "Olá"
    gemini

A chave digitada no terminal fica no ambiente privado do app e não é enviada ao repositório.

## Os dois CLIs não são a mesma ferramenta

Gemini CLI é o agente interativo de programação em TypeScript/Node.js. Gemini API CLI é um executável Go independente para chamadas diretas à API, análise de arquivos, geração de mídia e automação.

Este projeto executa as ferramentas upstream dentro do Debian em vez de reimplementar o motor dos CLIs em Kotlin. Assim, o comportamento continua sendo o dos projetos de código aberto. Os submódulos com o código-fonte são mantidos para consulta, auditoria e futuras integrações; o app Android instala os pacotes binários publicados pelos projetos oficiais para executar as ferramentas no Debian.

As modalidades de autenticação do Gemini CLI podem mudar. Consulte as instruções atuais do upstream para verificar quais contas e licenças são aceitas. Gemini API CLI usa uma credencial compatível com a Gemini API.

## Código-fonte preservado neste repositório

- Repositório móvel: https://github.com/768ull/Gemini-CLI-Mobile
- Gemini CLI fornecido: third_party/gemini-cli (submódulo, commit 053ce2762f7660e4a00de481240032db2a8efdd1)
- Gemini API CLI fornecido: third_party/gemini-api-cli (submódulo, commit 25b313634d75f39bb014eab39c68049bb888a43d)
- Upstream Gemini CLI: https://github.com/google-gemini/gemini-cli
- Upstream Gemini API CLI: https://github.com/google-gemini/gemini-api-cli
- Engine PRoot para Android: third_party/pr (submódulo, commit 863c117c91be5e87a7d4253d9f1a14e30cb73c9a)

Os CLIs são instalados de seus canais oficiais de distribuição: pacote npm e release Linux ARM64 com checksum.

## Requisitos do primeiro APK

- Android 9 ou superior (minSdk 28).
- Dispositivo ARM64 / arm64-v8a.
- Internet para a instalação inicial do Debian e das ferramentas.
- O APK não embute todo o sistema Debian; ele é baixado uma única vez e fica no armazenamento privado do aplicativo.

O primeiro alvo de compilação é ARM64. Outros ABIs não fazem parte desta versão inicial.

## Compilar

Clone o repositório com seus submódulos:

    git clone --recurse-submodules https://github.com/768ull/Gemini-CLI-Mobile.git
    cd Gemini-CLI-Mobile

A engine PRoot upstream declara compileSdk 37, que ainda é publicado como SDK Preview no Android 17. O script abaixo ajusta os três módulos upstream para API 36 estável antes de compilar; o app continua compatível com Android 17 e versões posteriores.

Prepare e compile o APK de desenvolvimento:

    bash scripts/prepare_android_build.sh
    third_party/pr/android/gradlew -p android :app:assembleDebug

O APK de desenvolvimento será criado em:

    android/app/build/outputs/apk/debug/app-debug.apk

A compilação usa JDK 17, Android SDK API 36, Android NDK 27.2.12479018 e CMake 3.22.1.

## GitHub Actions, APK e Releases

O workflow .github/workflows/android.yml compila o APK em pushes, pull requests e execuções manuais, e publica o arquivo como artifact do GitHub Actions.

Para publicar uma versão instalável e assinada, configure estes GitHub Actions Secrets:

- ANDROID_KEYSTORE_BASE64 — keystore codificada em Base64.
- ANDROID_KEYSTORE_PASSWORD — senha do keystore.
- ANDROID_KEY_ALIAS — alias da chave.
- ANDROID_KEY_PASSWORD — senha da chave.

Depois crie e envie uma tag no formato v1.0.0. O workflow compila o APK de release, ativa assinatura V1, V2, V3 e V4 e cria uma GitHub Release com o APK e o arquivo .idsig quando gerado. Sem os secrets, o workflow ainda compila e disponibiliza um APK debug para testes, mas não cria uma release assinada.

Cada execução do workflow recebe um versionCode crescente para preservar a possibilidade de atualização do APK em instalações posteriores.

Nunca envie o keystore ou senhas para o Git.
