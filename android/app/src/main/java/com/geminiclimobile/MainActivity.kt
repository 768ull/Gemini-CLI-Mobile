package com.geminiclimobile

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    var output by remember { mutableStateOf("") }

    fun appendOutput(chunk: String) {
        output = (output + chunk).takeLast(MAX_OUTPUT_CHARS)
    }

    fun runOperation(
        label: String,
        task: suspend ((String) -> Unit) -> Int
    ) {
        if (busy) return
        busy = true
        operation = label
        output = ""
        scope.launch {
            try {
                val code = task(::appendOutput)
                appendOutput("\n\n[processo finalizado: código $code]")
                linuxReady = isDebianInstalled(app)
                operation = if (code == 0) "Concluído" else "Concluído com erro"
            } catch (error: Exception) {
                appendOutput("\n\n[erro: ${error.message ?: error.javaClass.simpleName}]")
                operation = "Falha"
                linuxReady = isDebianInstalled(app)
            } finally {
                busy = false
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

    LaunchedEffect(Unit) {
        linuxReady = isDebianInstalled(app)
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
                Button(
                    onClick = {
                        runOperation("Instalando Debian ARM64") { onChunk ->
                            runPrCli(
                                app = app,
                                args = listOf("install", "debian"),
                                direct = false,
                                onOutput = onChunk
                            )
                        }
                    },
                    enabled = !busy && app.bootstrapSucceeded && !linuxReady,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (linuxReady) "Ambiente Linux instalado" else "Instalar ambiente Linux")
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
                Text("Ferramentas Gemini", fontWeight = FontWeight.SemiBold)
                Text(
                    "Instala Node.js 22, Gemini CLI (@google/gemini-cli) e Gemini API CLI (Linux ARM64).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        val script = context.assets.open("install-gemini-tools.sh")
                            .bufferedReader()
                            .use { it.readText() }
                        val prCli = File(app.prefixDir, "bin/pr-cli").absolutePath
                        val args = listOf(
                            prCli, "login", "debian", "--user", "root", "--",
                            "/bin/bash", "-lc", script
                        )
                        runOperation("Instalando os CLIs oficiais") { onChunk ->
                            runPrCli(
                                app = app,
                                args = args,
                                direct = true,
                                onOutput = onChunk
                            )
                        }
                    },
                    enabled = !busy && linuxReady,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Instalar Gemini CLI + Gemini API CLI")
                }
                Text(
                    "A instalação dos CLIs é feita dentro do Debian e pode levar alguns minutos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                Button(
                    onClick = { openTerminal("gemini") },
                    enabled = !busy && linuxReady,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Gemini CLI")
                }
                Button(
                    onClick = { openTerminal("gemini-api") },
                    enabled = !busy && linuxReady,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Gemini API CLI")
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

        if (output.isNotBlank()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    Text("Saída do processo", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = output,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Text(
            "Para autenticar pela API, abra o Terminal Linux e configure GEMINI_API_KEY na sessão. O Gemini CLI também pode oferecer seus próprios fluxos de login, conforme as permissões da conta.",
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

private const val MAX_OUTPUT_CHARS = 16000
const val EXTRA_COMMAND = "com.geminiclimobile.extra.COMMAND"
