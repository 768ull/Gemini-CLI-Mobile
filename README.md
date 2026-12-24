# Gemini CLI Mobile

Aplicativo Android nativo para executar Gemini CLI e Gemini API CLI em um ambiente Linux ARM64 integrado ao próprio app.

## Recursos

- Interface nativa em Kotlin e Jetpack Compose; não usa WebView.
- Debian ARM64 instalado no armazenamento privado do aplicativo.
- Linux sem root e sem exigir Termux.
- Gemini CLI instalado pelo pacote npm oficial @google/gemini-cli.
- Gemini API CLI instalado pelo release oficial Linux ARM64 com verificação SHA-256.
- Instalação automática sob demanda do Debian ARM64, Node.js e CLIs oficiais ao tocar em Abrir.
- Atalhos para abrir Gemini CLI, Gemini API CLI e um terminal Linux geral sem digitar comandos.
- Git e GitHub CLI oficial (gh) instalados automaticamente com ferramentas de programação ARM64.
- Conexão GitHub por login oficial no navegador/device flow, com gh auth setup-git para Git HTTPS.
- Atalhos para os aplicativos Android e sites oficiais do Google Gemini e GitHub.
- Fontes dos dois CLIs fornecidos preservadas como submódulos em third_party/.

## Como o Linux funciona

O Android já usa um kernel Linux. Um aplicativo Android comum não pode substituir o kernel ativo do telefone nem iniciar outro kernel sem root, suporte de virtualização ou uma ROM/ambiente de boot próprio.

Por isso, este projeto usa o kernel Linux do próprio Android e executa uma distribuição Debian completa em espaço de usuário por meio de PRoot. O Debian oferece bash, apt, coreutils, Node.js e os CLIs, sem tentar instalar um segundo kernel dentro do APK.

A engine Android PRoot é integrada como submódulo em third_party/pr, fixada em um commit e preservada com seus submódulos e licenças. Consulte THIRD_PARTY_NOTICES.md.

## Primeira utilização

1. Instale e abra o APK.
2. Toque em **Abrir Gemini CLI**, **Abrir Gemini API CLI** ou use **Programação e GitHub** para preparar Git/GitHub CLI.
3. O aplicativo verifica automaticamente se o Debian ARM64, Node.js 22 e os CLIs oficiais estão instalados. Se algo estiver faltando, instala no ambiente privado do app e inicia a ferramenta escolhida ao terminar.
4. Para abrir um shell Linux comum, toque em **Terminal Linux**.

Não é necessário digitar comandos para instalar ou iniciar os dois CLIs. É necessária conexão à internet e espaço livre para o Debian, Node.js e ferramentas. A primeira instalação baixa os componentes e pode levar algum tempo.

A tela inicial apresenta uma porcentagem geral calculada pelas etapas concluídas (Debian, pacotes Linux/ferramentas, Node.js, GitHub CLI, Gemini CLI, Gemini API CLI e verificação final), além de indicar o item em andamento e os itens pendentes. O instalador Debian não fornece uma porcentagem uniforme de bytes para todos os downloads; por isso, o indicador é por etapas, não uma falsa medição exata de cada arquivo. O item **Execução do Terminal em Tempo Real** abre uma página separada para acompanhar os comandos, mensagens e saída do instalador sem ocupar a tela inicial.

### Autenticação e GitHub

A instalação é automática, mas as contas continuam exigindo aprovação do titular:

- **Chat nativo do aplicativo:** usa a chave Gemini API cadastrada em Configurações. A chave é protegida pelo Android e permanece exclusiva do chat nativo; nunca é copiada para o Debian nem enviada ao terminal.
- **Gemini CLI — chave própria:** em Configurações, cadastre uma chave na seção **Chave da API do Gemini CLI**. Ela é armazenada separadamente, criptografada pelo Android e disponibilizada somente ao comando do Gemini CLI que usa chave. Não é a chave do chat nativo.
- **Gemini CLI — login Google:** toque em **Entrar com conta Google no Gemini CLI** para usar o fluxo oficial **Sign in with Google**. O aplicativo encaminha o endereço OAuth ao navegador do Android e permite que o retorno local continue a autenticação. O login Google e a chave própria do CLI são métodos alternativos; escolha um deles. Nenhum deles utiliza a chave do chat nativo.
- **Gemini API CLI:** também mantém seu fluxo de autenticação próprio; não reutiliza a chave do chat nativo.
- **GitHub CLI:** toque em **Conectar conta GitHub**. O gh auth login inicia o fluxo oficial web/device. O terminal mostra o código e oferece o botão **Ativar no GitHub** para abrir github.com/login/device; conclua a aprovação nessa página. Em seguida, o aplicativo executa gh auth setup-git para conectar o Git ao login HTTPS.
- **GitHub Mobile e Gemini:** os botões abrem os aplicativos oficiais se já estiverem instalados; caso contrário, abrem as páginas oficiais da Play Store.

O app instala Git, GitHub CLI (gh), OpenSSH, compiladores básicos, CMake e Python 3 no Debian ARM64. Depois da conexão, o terminal já permite trabalhar com gh repo, gh issue, gh pr, Git, branches, clone, commit, push e pull. O app não cria tokens por você: a autorização é concedida diretamente ao GitHub e armazenada dentro do diretório privado do app, sem inserir credenciais no repositório.

## Serviços e servidores oficiais

O Gemini CLI instalado é o pacote oficial @google/gemini-cli; o Gemini API CLI vem do projeto oficial google-gemini/gemini-api-cli. Eles se conectam diretamente aos serviços/API do Google usando os fluxos oficiais de autenticação, sem um proxy de terceiros configurado pelo aplicativo.

Atalhos oficiais:
- Site do Gemini: https://gemini.google.com/app
- Aplicativo Gemini para Android: https://play.google.com/store/apps/details?id=com.google.android.apps.bard
- Documentação da Gemini API: https://ai.google.dev/gemini-api/docs
- Google AI Studio para criar uma chave: https://aistudio.google.com/app/apikey
- GitHub: https://github.com
- Aplicativo GitHub para Android: https://play.google.com/store/apps/details?id=com.github.android

O botão de aplicativo tenta abrir o pacote Android oficial já instalado no telefone; se ele não estiver presente, abre sua página oficial na Play Store.

## Os dois CLIs

Gemini CLI é o agente interativo de programação em TypeScript/Node.js. Gemini API CLI é um executável Go independente para chamadas diretas à API, análise de arquivos, geração de mídia e automação.

O aplicativo executa as ferramentas upstream dentro do Debian em vez de reimplementar os motores em Kotlin. Os submódulos com os fontes são mantidos para consulta e futuras integrações; os pacotes oficiais são instalados no ambiente Linux.

As modalidades e telas de autenticação dos CLIs podem mudar. Consulte as instruções atuais do upstream para verificar quais contas e licenças são aceitas. A chave do chat nativo, a chave exclusiva do Gemini CLI e o login Google são fluxos separados.

## Código-fonte preservado neste repositório

- Gemini CLI: third_party/gemini-cli
- Gemini API CLI: third_party/gemini-api-cli
- Engine PRoot Android: third_party/pr
- Upstream Gemini CLI: https://github.com/google-gemini/gemini-cli
- Upstream Gemini API CLI: https://github.com/google-gemini/gemini-api-cli

Os CLIs são instalados de seus canais oficiais: pacote npm e release Linux ARM64 com checksum.

## Requisitos

- Android 9 ou superior (minSdk 28).
- Dispositivo ARM64 / arm64-v8a.
- Internet para a instalação inicial do Debian e das ferramentas.
- O APK não embute a distribuição Debian inteira; ela é baixada uma vez e fica no armazenamento privado do aplicativo.

O primeiro alvo de compilação é ARM64. Outros ABIs não fazem parte desta versão inicial.

## Compilar

Clone o repositório com seus submódulos:

    git clone --recurse-submodules https://github.com/768ull/Gemini-CLI-Mobile.git
    cd Gemini-CLI-Mobile

Compile o APK de desenvolvimento:

    bash scripts/prepare_android_build.sh
    third_party/pr/android/gradlew -p android :app:assembleDebug

O APK será criado em:

    android/app/build/outputs/apk/debug/app-debug.apk

A compilação usa JDK 17, Android SDK API 37 (plataforma 37.2), Android NDK 27.2.12479018 e CMake 3.22.1.

## GitHub Actions, APK e Releases

O workflow .github/workflows/android.yml compila o APK em pushes, pull requests e execuções manuais, e publica o arquivo como artifact do GitHub Actions.

Para publicar uma versão instalável e assinada, configure estes GitHub Actions Secrets:

- ANDROID_KEYSTORE_BASE64 — keystore codificada em Base64.
- ANDROID_KEYSTORE_PASSWORD — senha do keystore.
- ANDROID_KEY_ALIAS — alias da chave.
- ANDROID_KEY_PASSWORD — senha da chave.

Depois crie e envie uma tag no formato v1.0.0. O workflow compila o APK de release, ativa assinatura V1, V2, V3 e V4 e cria uma GitHub Release com o APK e o arquivo .idsig quando gerado. Sem os secrets, o workflow compila e disponibiliza um APK debug para testes, mas não cria uma release assinada.

Cada execução do workflow recebe um versionCode crescente para preservar a possibilidade de atualização do APK em instalações posteriores.

Nunca envie o keystore ou senhas para o Git.
