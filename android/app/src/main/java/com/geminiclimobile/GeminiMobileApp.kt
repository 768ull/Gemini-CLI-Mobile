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

    fun syncGeminiKeyToDebian(): Boolean {
        val rootCandidates = listOf(
            File(prefixDir, "var/lib/pr/containers/debian/rootfs"),
            File(prefixDir, "var/lib/pr/installed-rootfs/debian")
        )
        val rootFs = rootCandidates.firstOrNull { File(it, "root").isDirectory } ?: return false
        val envFile = File(rootFs, "root/.config/gemini-cli-mobile/env")
        val key = SecureApiKeyStore.get(this)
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
        appendTerminalLog("\n[API KEY] GEMINI_API_KEY sincronizada com o terminal; valor ocultado.\n")
        return true
    }

    fun removeGeminiKeyFromDebian() {
        syncGeminiKeyToDebian()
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
    }

    private companion object {
        const val BOOTSTRAP_VERSION = 1
    }
}
