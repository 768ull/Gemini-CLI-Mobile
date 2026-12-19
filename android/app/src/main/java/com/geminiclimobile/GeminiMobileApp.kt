package com.geminiclimobile

import android.app.Application
import android.net.ConnectivityManager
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

    var environmentPrepared by mutableStateOf(false)\n        private set\n\n    var setupPercent by mutableStateOf(0)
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
        setupPercent = 0
        setupCurrentStep = "Preparando para abrir $label"
        setupTasks = defaultSetupTasks
        setupIsRunning = true
        setupError = ""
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
    }

    fun completeSetup() {
        setupPercent = 100
        setupTasks = setupTasks.map { it.copy(status = "completed") }
        setupCurrentStep = "Todos os componentes estão prontos"
        setupIsRunning = false
        setupError = ""
        appendTerminalLog("\n[100%] Preparação concluída.\n")
    }

    fun failSetup(message: String) {
        setupIsRunning = false
        setupError = message
        setupCurrentStep = "A preparação foi interrompida"
        val runningIndex = setupTasks.indexOfFirst { it.status == "running" }
        if (runningIndex >= 0) {
            setupTasks = setupTasks.mapIndexed { index, item ->
                if (index == runningIndex) item.copy(status = "failed") else item
            }
        }
        appendTerminalLog("\n[ERRO] $message\n")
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
            val connectivity = getSystemService(ConnectivityManager::class.java)
                ?: return emptyList()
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
        bootstrapSucceeded = PrBootstrap(this, this, BOOTSTRAP_VERSION).run()
    }

    private companion object {
        const val BOOTSTRAP_VERSION = 1
    }
}
