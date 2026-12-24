package com.geminiclimobile

import android.app.Application
import android.net.ConnectivityManager
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import id.or.oo.pr.engine.NetworkDns
import id.or.oo.pr.engine.ProotHost
import id.or.oo.pr.session.PrBootstrap
import java.io.File
import java.net.Inet6Address
import kotlin.jvm.JvmName

class GeminiMobileApp : Application(), ProotHost {

    data class SetupTask(val key: String, val title: String, val status: String = "pending")

    private val defaultSetupTasks = listOf(
        SetupTask("debian", "Debian ARM64"),
        SetupTask("base", "Pacotes Linux, Git, SSH e ferramentas de compilação"),
        SetupTask("node", "Node.js 22 e npm"),
        SetupTask("github_cli", "GitHub CLI oficial"),
        SetupTask("gemini_cli", "Gemini CLI oficial"),
        SetupTask("gemini_api", "Gemini API CLI oficial"),
        SetupTask("verify", "Verificação final dos componentes")
    )

    var environmentPrepared by mutableStateOf(false)
        private set
    var setupPercent by mutableStateOf(0)
        private set
    var setupCurrentStep by mutableStateOf("Aguardando instalação")
        private set
    var setupTasks by mutableStateOf(defaultSetupTasks)
        private set
    var setupIsRunning by mutableStateOf(false)
        private set
    var setupError by mutableStateOf("")
        private set
    var terminalExecutionLog by mutableStateOf("")
        private set

    fun beginSetup(label: String) {
        environmentPrepared = false
        setupPercent = 0
        setupCurrentStep = "Preparando $label"
        setupTasks = defaultSetupTasks
        setupIsRunning = true
        setupError = ""
        getSharedPreferences("setup_state", MODE_PRIVATE)
            .edit().putBoolean("environment_prepared", false).putInt("setup_percent", 0).apply()
        terminalExecutionLog = "> Iniciando preparação para $label\n"
    }

    fun appendTerminalLog(text: String) {
        if (text.isEmpty()) return
        terminalExecutionLog = (terminalExecutionLog + text).takeLast(120_000)
    }

    fun setSetupStage(key: String, label: String, startPercent: Int? = null) {
        val index = setupTasks.indexOfFirst { it.key == key }
        if (index >= 0) {
            setupTasks = setupTasks.mapIndexed { itemIndex, item ->
                item.copy(status = when {
                    itemIndex < index -> "completed"
                    itemIndex == index -> "running"
                    else -> "pending"
                })
            }
        }
        if (startPercent != null) setupPercent = maxOf(setupPercent, startPercent.coerceIn(0, 100))
        setupCurrentStep = label
        getSharedPreferences("setup_state", MODE_PRIVATE).edit().putInt("setup_percent", setupPercent).apply()
    }

    fun completeSetupStep(percent: Int, key: String, label: String) {
        val index = setupTasks.indexOfFirst { it.key == key }
        if (index >= 0) {
            setupTasks = setupTasks.mapIndexed { itemIndex, item ->
                item.copy(status = when {
                    itemIndex <= index -> "completed"
                    itemIndex == index + 1 -> "running"
                    else -> "pending"
                })
            }
        }
        setupPercent = maxOf(setupPercent, percent.coerceIn(0, 100))
        setupCurrentStep = label
        getSharedPreferences("setup_state", MODE_PRIVATE).edit().putInt("setup_percent", setupPercent).apply()
    }

    fun completeSetup() {
        environmentPrepared = true
        setupPercent = 100
        setupTasks = setupTasks.map { it.copy(status = "completed") }
        setupCurrentStep = "Todos os componentes estão prontos"
        setupIsRunning = false
        setupError = ""
        getSharedPreferences("setup_state", MODE_PRIVATE)
            .edit().putBoolean("environment_prepared", true).putInt("setup_percent", 100).apply()
        appendTerminalLog("\n[100%] Preparação concluída.\n")
    }

    fun failSetup(message: String) {
        environmentPrepared = false
        setupIsRunning = false
        setupError = message
        setupCurrentStep = "A preparação foi interrompida"
        getSharedPreferences("setup_state", MODE_PRIVATE).edit().putBoolean("environment_prepared", false).apply()
        val runningIndex = setupTasks.indexOfFirst { it.status == "running" }
        if (runningIndex >= 0) {
            setupTasks = setupTasks.mapIndexed { index, item ->
                if (index == runningIndex) item.copy(status = "failed") else item
            }
        }
        appendTerminalLog("\n[ERRO] $message\n")
    }

    private fun debianRootFs(): File? {
        val rootCandidates = listOf(
            File(prefixDir, "var/lib/pr/containers/debian/rootfs"),
            File(prefixDir, "var/lib/pr/installed-rootfs/debian")
        )
        return rootCandidates.firstOrNull { File(it, "root").isDirectory }
    }

    fun syncCliApiKeyToDebian(): Boolean {
        val rootFs = debianRootFs() ?: return false
        val envFile = File(rootFs, "root/.config/gemini-cli-mobile/cli-api-key.env")
        val key = SecureCliApiKeyStore.get(this)
        if (key.isNullOrBlank()) {
            envFile.delete()
            return true
        }
        val encoded = Base64.encodeToString(key.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        envFile.parentFile?.mkdirs()
        envFile.writeText("export GEMINI_API_KEY=\"$(printf '%s' '$encoded' | base64 -d)\"\n")
        envFile.setReadable(false, false)
        envFile.setReadable(true, true)
        envFile.setWritable(false, false)
        envFile.setWritable(true, true)
        appendTerminalLog("\n[CLI API KEY] Chave própria do Gemini CLI sincronizada no ambiente privado; valor ocultado.\n")
        return true
    }

    fun removeCliApiKeyFromDebian() {
        val rootFs = debianRootFs() ?: return
        File(rootFs, "root/.config/gemini-cli-mobile/cli-api-key.env").delete()
    }

    private fun clearLegacyTerminalApiKey() {
        val rootFs = debianRootFs() ?: return
        val legacyEnvFile = File(rootFs, "root/.config/gemini-cli-mobile/env")
        if (legacyEnvFile.exists() && legacyEnvFile.delete()) {
            appendTerminalLog(
                "\n[AUTH] Removida a cópia antiga da chave do chat nativo do ambiente do terminal. " +
                    "O login do Gemini CLI agora é independente.\n"
            )
        }
    }

    fun installAndroidBrowserBridge() {
        val rootFs = debianRootFs() ?: return
        val xdgOpen = File(rootFs, "usr/local/bin/xdg-open")
        xdgOpen.parentFile?.mkdirs()
        val dollar = 36.toChar()
        val shellScript = buildString {
            appendLine("#!/bin/sh")
            appendLine("URL=\"" + dollar + "{1:-}\"")
            appendLine("case \"" + dollar + "URL\" in")
            appendLine("  https://accounts.google.com/o/oauth2/*) ;;")
            appendLine("  *) exit 1 ;;")
            appendLine("esac")
            appendLine("TARGET=/root/.config/gemini-cli-mobile")
            appendLine("mkdir -p \"" + dollar + "TARGET\"")
            appendLine("TEMP=\"" + dollar + "TARGET/pending-browser-url.tmp\"")
            appendLine("printf '%s' \"" + dollar + "URL\" > \"" + dollar + "TEMP\"")
            appendLine("chmod 600 \"" + dollar + "TEMP\"")
            appendLine("mv -f \"" + dollar + "TEMP\" \"" + dollar + "TARGET/pending-browser-url\"")
            appendLine("exit 0")
        }
        xdgOpen.writeText(shellScript)
        xdgOpen.setExecutable(true, false)
    }
    fun clearPendingBrowserUrl() {
        val rootFs = debianRootFs() ?: return
        File(rootFs, "root/.config/gemini-cli-mobile/pending-browser-url").delete()
        File(rootFs, "root/.config/gemini-cli-mobile/pending-browser-url.tmp").delete()
    }

    fun takePendingBrowserUrl(): String? {
        val rootFs = debianRootFs() ?: return null
        val pending = File(rootFs, "root/.config/gemini-cli-mobile/pending-browser-url")
        if (!pending.isFile) return null
        val url = runCatching { pending.readText().trim() }.getOrNull()
        pending.delete()
        return url?.takeIf { it.startsWith("https://accounts.google.com/o/oauth2/") }
    }

    override val prefixDir: File
        get() = File(filesDir, "usr")

    override val homeDir: File
        get() = File(filesDir, "home")

    @get:JvmName("getProotPackageName")
    override val packageName: String
        get() = super.getPackageName()

    @get:JvmName("getProotCacheDir")
    override val cacheDir: File
        get() = super.getCacheDir()

    override val dnsServers: List<String>
        get() {
            val connectivity = getSystemService(ConnectivityManager::class.java) ?: return emptyList()
            val network = connectivity.activeNetwork ?: return emptyList()
            val link = connectivity.getLinkProperties(network) ?: return emptyList()
            val hasIpv6DefaultRoute = link.routes.any {
                it.destination.prefixLength == 0 && it.destination.address is Inet6Address
            }
            return NetworkDns.usableServers(link.dnsServers, hasIpv6DefaultRoute)
        }

    @Volatile
    var bootstrapSucceeded: Boolean = false
        private set

    override fun onCreate() {
        super.onCreate()
        environmentPrepared = getSharedPreferences("setup_state", MODE_PRIVATE)
            .getBoolean("environment_prepared", false)
        if (environmentPrepared) {
            setupPercent = 100
            setupTasks = defaultSetupTasks.map { it.copy(status = "completed") }
            setupCurrentStep = "Todos os componentes estão prontos"
        }
        bootstrapSucceeded = PrBootstrap(this, this, BOOTSTRAP_VERSION).run()
        if (bootstrapSucceeded) {
            clearLegacyTerminalApiKey()
            installAndroidBrowserBridge()
            syncCliApiKeyToDebian()
        }
    }

    private companion object {
        const val BOOTSTRAP_VERSION = 1
    }
}

        xdgOpen.writeText(
            """#!/bin/sh
URL="${dollar}{1:-}"
case "${dollar}URL" in
  https://accounts.google.com/o/oauth2/*) ;;
  *) exit 1 ;;
esac
TARGET=/root/.config/gemini-cli-mobile
mkdir -p "${dollar}TARGET"
TEMP="${dollar}TARGET/pending-browser-url.tmp"
printf '%s\n' "${dollar}URL" > "${dollar}TEMP"
chmod 600 "${dollar}TEMP"
mv -f "${dollar}TEMP" "${dollar}TARGET/pending-browser-url"
exit 0
"""
        )
        xdgOpen.setExecutable(true, false)
    }

    fun clearPendingBrowserUrl() {
        val rootFs = debianRootFs() ?: return
        File(rootFs, "root/.config/gemini-cli-mobile/pending-browser-url").delete()
        File(rootFs, "root/.config/gemini-cli-mobile/pending-browser-url.tmp").delete()
    }

    fun takePendingBrowserUrl(): String? {
        val rootFs = debianRootFs() ?: return null
        val pending = File(rootFs, "root/.config/gemini-cli-mobile/pending-browser-url")
        if (!pending.isFile) return null
        val url = runCatching { pending.readText().trim() }.getOrNull()
        pending.delete()
        return url?.takeIf { it.startsWith("https://accounts.google.com/o/oauth2/") }
    }

    override val prefixDir: File
        get() = File(filesDir, "usr")

    override val homeDir: File
        get() = File(filesDir, "home")

    @get:JvmName("getProotPackageName")
    override val packageName: String
        get() = super.getPackageName()

    @get:JvmName("getProotCacheDir")
    override val cacheDir: File
        get() = super.getCacheDir()

    override val dnsServers: List<String>
        get() {
            val connectivity = getSystemService(ConnectivityManager::class.java) ?: return emptyList()
            val network = connectivity.activeNetwork ?: return emptyList()
            val link = connectivity.getLinkProperties(network) ?: return emptyList()
            val hasIpv6DefaultRoute = link.routes.any {
                it.destination.prefixLength == 0 && it.destination.address is Inet6Address
            }
            return NetworkDns.usableServers(link.dnsServers, hasIpv6DefaultRoute)
        }

    @Volatile
    var bootstrapSucceeded: Boolean = false
        private set

    override fun onCreate() {
        super.onCreate()
        environmentPrepared = getSharedPreferences("setup_state", MODE_PRIVATE)
            .getBoolean("environment_prepared", false)
        if (environmentPrepared) {
            setupPercent = 100
            setupTasks = defaultSetupTasks.map { it.copy(status = "completed") }
            setupCurrentStep = "Todos os componentes estão prontos"
        }
        bootstrapSucceeded = PrBootstrap(this, this, BOOTSTRAP_VERSION).run()
        if (bootstrapSucceeded) {
            clearLegacyTerminalApiKey()
            installAndroidBrowserBridge()
        }
    }

    private companion object {
        const val BOOTSTRAP_VERSION = 1
    }
}
