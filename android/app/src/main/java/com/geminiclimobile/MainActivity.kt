package com.geminiclimobile

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.or.oo.pr.engine.ProotLauncher
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    HomeScreen(application as GeminiMobileApp)
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(app: GeminiMobileApp) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var linuxReady by remember { mutableStateOf(isDebianInstalled(app)) }
    var busy by remember { mutableStateOf(false) }
    var operation by remember { mutableStateOf("Pronto") }
    var markerBuffer by remember { mutableStateOf("") }

    fun appendOutput(chunk: String) {
        val lines = (markerBuffer + chunk).split("\n")
        markerBuffer = lines.last()
        lines.dropLast(1).forEach { rawLine ->
            val line = rawLine.trimEnd('\r')
            if (line.startsWith("__GEMINI_INSTALL_PROGRESS__|")) {
                val parts = line.split("|", limit = 4)
                if (parts.size == 4) {
                    val percent = parts[1].toIntOrNull() ?: 0
                    app.completeSetupStep(percent, parts[2], parts[3])
                    app.appendTerminalLog(">>> [$percent%] ${parts[3]}\n")
                }
            } else {
                app.appendTerminalLog(rawLine + "\n")
            }
        }
    }

    fun openTerminal(command: String? = null) {
        context.startActivity(
            Intent(context, TerminalActivity::class.java).apply {
                if (command != null) putExtra(EXTRA_COMMAND, command)
            }
        )
    }
    fun openOfficialUrl(url: String) {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    fun openOfficialApp(packageName: String, playStoreUrl: String) {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent != null) context.startActivity(launchIntent)
        else openOfficialUrl(playStoreUrl)
    }

    fun openCliAutomatically(command: String, label: String) {
        if (busy || !app.bootstrapSucceeded) return
        busy = true
        operation = "Preparando $label"
        markerBuffer = ""
        app.beginSetup(label)

        scope.launch {
            try {
                if (!isDebianInstalled(app)) {
                    app.setSetupStage("debian", "Baixando e instalando Debian ARM64", startPercent = 5)
                    app.appendTerminalLog("> pr-cli install debian\n")
                    operation = "Instalando Debian ARM64 automaticamente"
                    val linuxCode = runPrCli(
                        app = app,
                        args = listOf("install", "debian"),
                        direct = false,
                        onOutput = ::appendOutput
                    )
                    if (linuxCode != 0) {
                        throw IllegalStateException("A instalação do Debian terminou com código $linuxCode.")
                    }
                }
                linuxReady = isDebianInstalled(app)
                if (!linuxReady) {
                    throw IllegalStateException("O ambiente Debian não foi encontrado após a instalação.")
                }

                app.completeSetupStep(20, "debian", "Debian ARM64 instalado")
                val prCli = File(app.prefixDir, "bin/pr-cli").absolutePath
                val loginPrefix = listOf(
                    prCli, "login", "debian", "--user", "root", "--",
                    "/bin/bash", "-lc"
                )
                app.setSetupStage("base", "Verificando pacotes e ferramentas de programação")
                operation = "Verificando as ferramentas instaladas"
                app.appendTerminalLog("> Verificando Node.js, Git, SSH, Python, CMake e CLIs oficiais\n")
                val checkCode = runPrCli(
                    app = app,
                    args = loginPrefix + "command -v node >/dev/null 2>&1 && command -v npm >/dev/null 2>&1 && command -v gemini >/dev/null 2>&1 && command -v gemini-api >/dev/null 2>&1 && command -v git >/dev/null 2>&1 && command -v gh >/dev/null 2>&1 && command -v ssh >/dev/null 2>&1 && command -v python3 >/dev/null 2>&1 && command -v cmake >/dev/null 2>&1 && command -v cc >/dev/null 2>&1 && command -v make >/dev/null 2>&1",
                    direct = true,
                    onOutput = ::appendOutput
                )

                if (checkCode != 0) {
                    app.setSetupStage("base", "Instalando pacotes Linux e ferramentas de programação", startPercent = 22)
                    operation = "Instalando ferramentas Linux e CLIs oficiais"
                    app.appendTerminalLog("> bash install-gemini-tools.sh\n")
                    val installScript = context.assets.open("install-gemini-tools.sh")
                        .bufferedReader()
                        .use { it.readText() }
                    val installCode = runPrCli(
                        app = app,
                        args = loginPrefix + installScript,
                        direct = true,
                        onOutput = ::appendOutput
                    )
                    if (installCode != 0) {
                        throw IllegalStateException("A instalação dos CLIs terminou com código $installCode.")
                    }
                }

                if (checkCode == 0) {
                    app.completeSetup()
                    app.appendTerminalLog("Os componentes já estavam instalados; nenhuma reinstalação foi necessária.\n")
                } else {
                    app.completeSetup()
                }
                operation = "Abrindo $label"
                openTerminal(command)
            } catch (error: Exception) {
                val message = error.message ?: error.javaClass.simpleName
                app.failSetup(message)
                operation = "Não foi possível abrir $label"
                linuxReady = isDebianInstalled(app)
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(Unit) {
        linuxReady = isDebianInstalled(app)
        if (linuxReady && app.setupPercent == 0) {
            app.completeSetupStep(20, "debian", "Debian ARM64 já estava instalado")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Gemini CLI Mobile",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Terminal Android nativo com ambiente Linux ARM64 integrado.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Ambiente Linux", fontWeight = FontWeight.SemiBold)
                Text(
                    text = when {
                        !app.bootstrapSucceeded -> "A engine nativa não conseguiu preparar os arquivos."
                        linuxReady -> "Debian ARM64 instalado"
                        else -> "Debian ainda não instalado"
                    },
                    color = if (linuxReady && app.bootstrapSucceeded) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Text(
                    text = "O app usa o kernel Linux do Android e executa o Debian em espaço de usuário por PRoot. Não precisa de root.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Não é necessário instalar manualmente. Ao abrir um dos CLIs, o aplicativo prepara o Debian automaticamente quando necessário.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Preparação do ambiente", fontWeight = FontWeight.SemiBold)
                    Text(
                        "${app.setupPercent}%",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                LinearProgressIndicator(
                    progress = { app.setupPercent / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
                val completedTasks = app.setupTasks.count { it.status == "completed" }
                val remainingTasks = app.setupTasks.size - completedTasks
                Text(
                    "$completedTasks de ${app.setupTasks.size} etapas concluídas • faltam $remainingTasks",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(app.setupCurrentStep, style = MaterialTheme.typography.bodyMedium)
                app.setupTasks.forEach { task ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                when (task.status) {
                                    "completed" -> "✓"
                                    "running" -> "●"
                                    "failed" -> "✕"
                                    else -> "○"
                                },
                                color = when (task.status) {
                                    "completed" -> MaterialTheme.colorScheme.primary
                                    "failed" -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Text(task.title, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            when (task.status) {
                                "completed" -> "Concluído"
                                "running" -> "Em andamento"
                                "failed" -> "Falhou"
                                else -> "Pendente"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (app.setupError.isNotBlank()) {
                    Text(
                        app.setupError,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Abrir", fontWeight = FontWeight.SemiBold)
                Text(
                    "Toque no botão desejado. O app verifica e instala automaticamente o que estiver faltando; você não precisa digitar comandos para iniciar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = { openCliAutomatically("gemini", "Gemini CLI") },
                    enabled = !busy && app.bootstrapSucceeded,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Abrir Gemini CLI")
                }
                Button(
                    onClick = { openCliAutomatically("gemini-api", "Gemini API CLI") },
                    enabled = !busy && app.bootstrapSucceeded,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Abrir Gemini API CLI")
                }
                OutlinedButton(
                    onClick = { openTerminal() },
                    enabled = !busy && linuxReady,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Terminal Linux")
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Programação e GitHub", fontWeight = FontWeight.SemiBold)
                Text("O ambiente inclui Git, GitHub CLI (gh), SSH, Python 3, compiladores e CMake. Conecte sua conta uma vez para usar repositórios, branches, Issues, Pull Requests e Git por HTTPS.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = { openCliAutomatically("github-login", "Conectar GitHub") }, enabled = !busy && app.bootstrapSucceeded, modifier = Modifier.fillMaxWidth()) { Text("Conectar conta GitHub") }
                OutlinedButton(onClick = { openCliAutomatically("github-cli", "GitHub CLI") }, enabled = !busy && app.bootstrapSucceeded, modifier = Modifier.fillMaxWidth()) { Text("Abrir GitHub CLI e Git") }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Execução do Terminal em Tempo Real", fontWeight = FontWeight.SemiBold)
                Text(
                    "Abra uma tela separada para acompanhar os comandos executados, as mensagens dos instaladores e toda a saída em tempo real.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = {
                        context.startActivity(Intent(context, InstallationLogActivity::class.java))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Abrir execução do terminal")
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Conexões oficiais", fontWeight = FontWeight.SemiBold)
                Text("Acesse os serviços oficiais diretamente. Se o aplicativo Android já estiver instalado, ele será aberto; caso contrário, a página oficial da Play Store será mostrada.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = { openOfficialApp("com.google.android.apps.bard", "https://play.google.com/store/apps/details?id=com.google.android.apps.bard") }, modifier = Modifier.fillMaxWidth()) { Text("Abrir aplicativo oficial Gemini") }
                OutlinedButton(onClick = { openOfficialUrl("https://gemini.google.com/app") }, modifier = Modifier.fillMaxWidth()) { Text("Site oficial Gemini") }
                Button(onClick = { openOfficialApp("com.github.android", "https://play.google.com/store/apps/details?id=com.github.android") }, modifier = Modifier.fillMaxWidth()) { Text("Abrir aplicativo oficial GitHub") }
                OutlinedButton(onClick = { openOfficialUrl("https://github.com") }, modifier = Modifier.fillMaxWidth()) { Text("Site oficial GitHub") }
                OutlinedButton(onClick = { openOfficialUrl("https://aistudio.google.com/app/apikey") }, modifier = Modifier.fillMaxWidth()) { Text("Google AI Studio — chaves da API") }
                OutlinedButton(onClick = { openOfficialUrl("https://ai.google.dev/gemini-api/docs") }, modifier = Modifier.fillMaxWidth()) { Text("Documentação oficial Gemini API") }
                OutlinedButton(onClick = { openOfficialUrl("https://cli.github.com/manual/") }, modifier = Modifier.fillMaxWidth()) { Text("Manual oficial GitHub CLI") }
            }
        }

        if (busy) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator()
                Text(operation, modifier = Modifier.padding(top = 8.dp))
            }
        } else {
            Text(operation, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }


        Text(
            "A instalação e a abertura são automáticas. Na primeira utilização, o Gemini CLI pode solicitar login com sua conta Google; o Gemini API CLI pode solicitar uma chave da Gemini API.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private suspend fun runPrCli(
    app: GeminiMobileApp,
    args: List<String>,
    direct: Boolean,
    onOutput: (String) -> Unit
): Int = withContext(Dispatchers.IO) {
    val launcher = ProotLauncher(app)
    val session = if (direct) {
        launcher.startCustomSession(args, rows = 30, cols = 100)
    } else {
        launcher.runCommand(args, rows = 30, cols = 100)
    } ?: throw IllegalStateException("Não foi possível iniciar a sessão PRoot.")

    val buffer = ByteArray(8192)
    try {
        while (true) {
            val count = session.read(buffer)
            if (count < 0) break
            if (count > 0) {
                val chunk = String(buffer, 0, count, Charsets.UTF_8)
                withContext(Dispatchers.Main.immediate) {
                    onOutput(chunk)
                }
            }
        }

        var attempts = 0
        while (session.exitCode == null && attempts < 60) {
            Thread.sleep(50)
            attempts++
        }
        session.exitCode ?: -1
    } finally {
        session.close()
    }
}

private fun isDebianInstalled(app: GeminiMobileApp): Boolean {
    val prefix = app.prefixDir
    val modern = File(prefix, "var/lib/pr/containers/debian/rootfs")
    val legacy = File(prefix, "var/lib/pr/installed-rootfs/debian")
    return modern.isDirectory || legacy.isDirectory
}

const val EXTRA_COMMAND = "com.geminiclimobile.extra.COMMAND"
