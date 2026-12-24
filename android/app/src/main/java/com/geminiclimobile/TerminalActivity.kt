package com.geminiclimobile

import android.content.Intent
import android.content.ClipboardManager
import android.widget.Toast
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import id.or.oo.pr.engine.ProotLauncher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.connectbot.terminal.SelectionController
import org.connectbot.terminal.Terminal
import org.connectbot.terminal.TerminalEmulatorFactory

class TerminalActivity : ComponentActivity() {

    private var activeSession: ProotLauncher.Session? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UiPreferences.applyTo(this)

        val app = application as GeminiMobileApp
        val command = intent.getStringExtra(EXTRA_COMMAND)
        if (command == "gemini" || command == "gemini-api") {
            app.installAndroidBrowserBridge()
            app.clearPendingBrowserUrl()
        }
        val session = try {
            if (command == null) {
                ProotLauncher(app).startSession("debian", rows = 40, cols = 120)
            } else {
                val safeCommand = when (command) {
                    "gemini" -> "export PATH=/usr/local/bin:\$PATH; unset GEMINI_API_KEY GOOGLE_API_KEY; exec gemini"
                    "gemini-key" -> "export PATH=/usr/local/bin:\$PATH; source /root/.config/gemini-cli-mobile/cli-api-key.env 2>/dev/null || { echo 'Configure primeiro a chave exclusiva do Gemini CLI nas Configurações.'; exit 1; }; unset GOOGLE_API_KEY; exec gemini"
                    "gemini-api" -> "export PATH=/usr/local/bin:\$PATH; unset GEMINI_API_KEY GOOGLE_API_KEY; gemini-api whoami >/dev/null 2>&1 || gemini-api auth login || exit; exec gemini-api"
                    "github-login" -> "if gh auth status --hostname github.com >/dev/null 2>&1; then echo GitHub-ja-conectado; else gh auth login --hostname github.com --git-protocol https --web; fi; if gh auth status --hostname github.com >/dev/null 2>&1; then gh auth setup-git; echo Git-configurado-para-GitHub; fi; exec bash -l"
                    "github-cli" -> "echo GitHub-CLI-e-Git-prontos; gh auth status --hostname github.com 2>&1 || true; echo Use-gh-repo-gh-issue-gh-pr-e-Git-normalmente; exec bash -l"
                    else -> "exec bash -l"
                }
                val prCli = java.io.File(app.prefixDir, "bin/pr-cli").absolutePath
                ProotLauncher(app).startCustomSession(
                    listOf(
                        prCli, "login", "debian", "--user", "root", "--",
                        "/bin/bash", "-lc", safeCommand
                    ),
                    rows = 40,
                    cols = 120
                )
            }
        } catch (_: Exception) {
            null
        }

        if (session == null) {
            finish()
            return
        }
        activeSession = session

        if (command == "gemini" || command == "gemini-api") {
            lifecycleScope.launch {
                while (isActive) {
                    val loginUrl = withContext(Dispatchers.IO) { app.takePendingBrowserUrl() }
                    if (!loginUrl.isNullOrBlank()) {
                        runCatching {
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(loginUrl)))
                        }
                    }
                    delay(250)
                }
            }
        }

        val terminalEmulator = TerminalEmulatorFactory.create(
            looper = android.os.Looper.getMainLooper(),
            initialRows = 40,
            initialCols = 120,
            defaultForeground = Color.White,
            defaultBackground = Color(0xFF111318),
            onKeyboardInput = { data -> session.write(data) },
            onResize = { dimensions -> session.resize(dimensions.rows, dimensions.columns) }
        )

        lifecycleScope.launch(Dispatchers.IO) {
            val buffer = ByteArray(8192)
            while (true) {
                val count = session.read(buffer)
                if (count < 0) break
                if (count > 0) terminalEmulator.writeInput(buffer, 0, count)
            }
        }

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF111318)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .imePadding()
                    ) {
                        var selectionController by remember {
                            mutableStateOf<SelectionController?>(null)
                        }
                        val systemClipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager

                        fun pasteClipboardToTerminal() {
                            val clip = systemClipboard.primaryClip
                            if (clip == null || clip.itemCount == 0) {
                                Toast.makeText(this@TerminalActivity, "A área de transferência está vazia.", Toast.LENGTH_SHORT).show()
                                return
                            }
                            val text = runCatching {
                                clip.getItemAt(0).coerceToText(this@TerminalActivity).toString()
                            }.getOrDefault("")
                            if (text.isNotEmpty()) {
                                session.write(text.toByteArray(Charsets.UTF_8))
                            } else {
                                Toast.makeText(this@TerminalActivity, "Não há texto para colar no terminal.", Toast.LENGTH_SHORT).show()
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                when (command) {
                                    "gemini" -> "Gemini CLI · Login Google opcional"
                                    "gemini-key" -> "Gemini CLI · Chave de API independente"
                                    "gemini-api" -> "Gemini API CLI"
                                    "github-login" -> "Conectar GitHub"
                                    "github-cli" -> "GitHub CLI + Git"
                                    else -> "Terminal Linux"
                                },
                                color = Color.White
                            )
                            TextButton(onClick = {
                                if (command != "github-login") {
                                    session.write("gh auth login --hostname github.com --git-protocol https --web\n".toByteArray(Charsets.UTF_8))
                                }
                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/login/device")))
                            }) {
                                Text("Ativar no GitHub")
                            }
                            TextButton(onClick = { finish() }) {
                                Text("Fechar")
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { pasteClipboardToTerminal() }) { Text("📋 Colar") }
                            TextButton(onClick = { selectionController?.selectAllVisible() }) { Text("Selecionar tela") }
                            TextButton(
                                onClick = {
                                    val copied = selectionController?.copySelection().orEmpty()
                                    if (copied.isBlank()) {
                                        Toast.makeText(this@TerminalActivity, "Selecione o texto do terminal antes de copiar.", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(this@TerminalActivity, "Texto copiado.", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            ) { Text("Copiar seleção") }
                            TextButton(onClick = { session.write(byteArrayOf(0x03)) }) { Text("Interromper (Ctrl+C)") }
                            TextButton(onClick = { session.write(byteArrayOf(0x04)) }) { Text("Enviar EOF (Ctrl+D)") }
                            TextButton(onClick = { session.write(byteArrayOf(0x1B)) }) { Text("Esc") }
                            TextButton(onClick = { session.write(byteArrayOf(0x09)) }) { Text("Tab") }
                        }

                        Terminal(
                            terminalEmulator = terminalEmulator,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            initialFontSize = 12.sp,
                            backgroundColor = Color(0xFF111318),
                            foregroundColor = Color.White,
                            keyboardEnabled = true,
                            showSoftKeyboard = true,
                            onSelectionControllerAvailable = { selectionController = it },
                            onPasteRequest = { pasteClipboardToTerminal() },
                            onTerminalTap = {
                                window.decorView.post {
                                    WindowCompat.getInsetsController(window, window.decorView)
                                        .show(WindowInsetsCompat.Type.ime())
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        UiPreferences.applyTo(this)
    }

    override fun onDestroy() {
        activeSession?.close()
        activeSession = null
        super.onDestroy()
    }
}
