package com.geminiclimobile

import android.Manifest
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import id.or.oo.pr.engine.ProotLauncher
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UiPreferences.applyTo(this)
        setContent {
            MaterialTheme(
                colorScheme = androidx.compose.material3.darkColorScheme(
                    primary = Color(0xFF8AB4F8),
                    onPrimary = Color(0xFF10233D),
                    primaryContainer = Color(0xFF293C59),
                    onPrimaryContainer = Color(0xFFDCE8FA),
                    background = Color(0xFF000000),
                    surface = Color(0xFF151515),
                    surfaceVariant = Color(0xFF303030),
                    onSurface = Color(0xFFF2F2F2),
                    onSurfaceVariant = Color(0xFFBDBDBD),
                    outline = Color(0xFF555555)
                )
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    HomeScreen(application as GeminiMobileApp)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        UiPreferences.applyTo(this)
    }
}

@Composable
private fun HomeScreen(app: GeminiMobileApp) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var conversations by remember {
        mutableStateOf(ChatHistoryStore.load(context).ifEmpty { listOf(ChatConversation()) })
    }
    var activeConversationId by remember { mutableStateOf(conversations.first().id) }
    var selectedModel by remember { mutableStateOf("gemini-2.5-flash") }
    var availableModels by remember { mutableStateOf(emptyList<String>()) }
    var modelStatus by remember { mutableStateOf("Adicione uma chave de API para carregar os modelos") }
    var composer by remember { mutableStateOf("") }
    var pendingFiles by remember { mutableStateOf(emptyList<PendingChatFile>()) }
    var sending by remember { mutableStateOf(false) }
    var sendStatus by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }
    val drawerState = androidx.compose.material3.rememberDrawerState(androidx.compose.material3.DrawerValue.Closed)
    var modelMenuOpen by remember { mutableStateOf(false) }
    var attachmentMenuOpen by remember { mutableStateOf(false) }
    var pluginDialogOpen by remember { mutableStateOf(false) }
    var settingsDialogOpen by remember { mutableStateOf(false) }
    var immersiveFullscreen by remember { mutableStateOf(UiPreferences.isImmersiveEnabled(context)) }
    var thinkingMode by remember { mutableStateOf(false) }
    var keyDialogOpen by remember { mutableStateOf(false) }
    var apiKeyInput by remember { mutableStateOf("") }
    var apiKeySaved by remember { mutableStateOf(SecureApiKeyStore.hasKey(context)) }
    var keySaving by remember { mutableStateOf(false) }
    var speechRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    var environmentBusy by remember { mutableStateOf(false) }

    val activeConversation = conversations.firstOrNull { it.id == activeConversationId }
        ?: conversations.first()

    fun saveConversations(updated: List<ChatConversation>) {
        conversations = updated.sortedByDescending { it.updatedAt }
        ChatHistoryStore.save(context, conversations)
    }

    fun updateConversation(conversation: ChatConversation) {
        val updated = conversations.map { if (it.id == conversation.id) conversation else it }
        saveConversations(updated)
    }

    fun createNewChat() {
        val newConversation = ChatConversation()
        saveConversations(listOf(newConversation) + conversations)
        activeConversationId = newConversation.id
        composer = ""
        pendingFiles = emptyList()
        notice = ""
    }

    fun openTerminal(command: String? = null) {
        context.startActivity(
            Intent(context, TerminalActivity::class.java).apply {
                if (command != null) putExtra(EXTRA_COMMAND, command)
            }
        )
    }

    fun refreshModels(apiKey: String) {
        scope.launch {
            modelStatus = "Carregando modelos disponíveis..."
            try {
                val models = withContext(Dispatchers.IO) { GeminiApiClient.listModels(apiKey) }
                availableModels = models
                if (models.isNotEmpty() && selectedModel !in models) selectedModel = models.first()
                modelStatus = if (models.isEmpty()) "Nenhum modelo compatível foi encontrado para esta chave."
                    else "${models.size} modelos disponíveis"
            } catch (error: Exception) {
                modelStatus = error.message ?: "Não foi possível carregar os modelos."
            }
        }
    }

    fun saveApiKey() {
        val key = apiKeyInput.trim()
        if (key.isBlank()) {
            keyDialogOpen = false
            return
        }
        keySaving = true
        try {
            SecureApiKeyStore.save(context, key)
            apiKeySaved = true
            app.appendTerminalLog("\n[API KEY] Chave da Gemini API configurada; valor ocultado.\n")
            app.syncGeminiKeyToDebian()
            apiKeyInput = ""
            keyDialogOpen = false
            refreshModels(key)
        } catch (error: Exception) {
            notice = error.message ?: "Não foi possível salvar a chave."
        } finally {
            keySaving = false
        }
    }

    fun startSpeechRecognition() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            notice = "O reconhecimento de voz não está disponível neste dispositivo."
            return
        }
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer?.destroy()
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { notice = "Pode falar..." }
            override fun onBeginningOfSpeech() { notice = "Ouvindo..." }
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() { notice = "Convertendo voz em texto..." }
            override fun onError(error: Int) {
                notice = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "Não consegui reconhecer a fala."
                    SpeechRecognizer.ERROR_AUDIO -> "Falha ao capturar o áudio."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permita o acesso ao microfone."
                    else -> "O reconhecimento de voz foi interrompido."
                }
            }
            override fun onResults(results: Bundle?) {
                val recognized = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                if (recognized.isNotBlank()) {
                    composer = listOf(composer, recognized).filter { it.isNotBlank() }.joinToString(" ")
                    notice = "Voz convertida em mensagem."
                } else {
                    notice = "Nenhuma fala foi reconhecida."
                }
            }
            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        recognizer.startListening(intent)
    }

    val microphonePermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startSpeechRecognition() else notice = "Permissão de microfone negada."
    }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val newFiles = uris.mapNotNull { uri -> describeFile(context, uri) }
        pendingFiles = (pendingFiles + newFiles).distinctBy { it.uri }.take(8)
        if (uris.isNotEmpty() && newFiles.isEmpty()) notice = "Não foi possível ler os arquivos selecionados."
    }

    val photosPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val newFiles = uris.mapNotNull { uri -> describeFile(context, uri) }
        pendingFiles = (pendingFiles + newFiles).distinctBy { it.uri }.take(8)
        if (uris.isNotEmpty() && newFiles.isEmpty()) notice = "Não foi possível carregar as fotos selecionadas."
    }

    val cameraPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            runCatching {
                val imageFile = File(context.cacheDir, "gemini-camera-${System.currentTimeMillis()}.jpg")
                imageFile.outputStream().use { output ->
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 92, output)) {
                        throw IllegalStateException("Não foi possível salvar a foto capturada.")
                    }
                }
                PendingChatFile(
                    uri = Uri.fromFile(imageFile),
                    displayName = imageFile.name,
                    mimeType = "image/jpeg",
                    sizeBytes = imageFile.length()
                )
            }.onSuccess { file ->
                pendingFiles = (pendingFiles + file).distinctBy { it.uri }.take(8)
                notice = "Foto adicionada à mensagem."
            }.onFailure { error ->
                notice = error.message ?: "Não foi possível adicionar a foto."
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { speechRecognizer?.destroy() }
    }

    fun sendMessage() {
        val prompt = composer.trim()
        if (prompt.isBlank() && pendingFiles.isEmpty()) return
        val apiKey = SecureApiKeyStore.get(context)
        if (apiKey.isNullOrBlank()) {
            settingsDialogOpen = true
            notice = "Configure sua chave em Configurações > Chave da Gemini API."
            return
        }
        if (sending) return

        val conversationBeforeSend = activeConversation
        val sendingConversationId = activeConversation.id
        val userMessage = ChatMessage(
            role = "user",
            text = prompt,
            attachmentNames = pendingFiles.map { it.displayName }
        )
        val withUser = conversationBeforeSend.copy(
            title = if (conversationBeforeSend.messages.isEmpty()) {
                prompt.take(44).ifBlank { pendingFiles.firstOrNull()?.displayName ?: "Nova conversa" }
            } else conversationBeforeSend.title,
            messages = conversationBeforeSend.messages + userMessage,
            updatedAt = System.currentTimeMillis()
        )
        updateConversation(withUser)
        val outgoingFiles = pendingFiles
        composer = ""
        pendingFiles = emptyList()
        sending = true
        sendStatus = "Preparando mensagem..."

        scope.launch {
            try {
                val reply = withContext(Dispatchers.IO) {
                    GeminiApiClient.generate(
                        context = context,
                        apiKey = apiKey,
                        model = selectedModel,
                        history = conversationBeforeSend.messages,
                        prompt = prompt,
                        attachments = outgoingFiles,
                        thinkingMode = thinkingMode
                    ) { stage ->
                        sendStatus = stage
                    }
                }
                val current = conversations.firstOrNull { it.id == sendingConversationId } ?: withUser
                val updatedUser = current.messages.lastOrNull { it.role == "user" }?.copy(files = reply.uploadedFiles)
                val messages = current.messages.toMutableList()
                if (updatedUser != null && messages.isNotEmpty()) messages[messages.lastIndex] = updatedUser
                messages.add(ChatMessage(role = "model", text = reply.text))
                updateConversation(current.copy(messages = messages, updatedAt = System.currentTimeMillis()))
                notice = ""
            } catch (error: Exception) {
                val message = error.message ?: "Ocorreu um erro ao conversar com o Gemini."
                val current = conversations.firstOrNull { it.id == activeConversationId } ?: withUser
                updateConversation(
                    current.copy(
                        messages = current.messages + ChatMessage(role = "model", text = "Não foi possível concluir a solicitação: $message"),
                        updatedAt = System.currentTimeMillis()
                    )
                )
            } finally {
                sending = false
                sendStatus = ""
            }
        }
    }

    fun prepareEnvironment() {
        if (environmentBusy || !app.bootstrapSucceeded) return
        environmentBusy = true
        app.beginSetup("ambiente de programação")
        app.appendTerminalLog("> Preparação única: Debian, Node.js, Git, GitHub CLI, Gemini CLI e Gemini API CLI\n")
        scope.launch {
            try {
                if (!isDebianInstalled(app)) {
                    app.setSetupStage("debian", "Baixando e instalando Debian ARM64", startPercent = 5)
                    val code = runPrCli(
                        app, listOf("install", "debian"), direct = false,
                        onOutput = { chunk -> app.appendTerminalLog(chunk) }
                    )
                    if (code != 0) throw IllegalStateException("A instalação do Debian terminou com código $code.")
                }
                val prCli = File(app.prefixDir, "bin/pr-cli").absolutePath
                val loginPrefix = listOf(prCli, "login", "debian", "--user", "root", "--", "/bin/bash", "-lc")
                app.setSetupStage("base", "Verificando as ferramentas instaladas")
                val check = runPrCli(
                    app,
                    loginPrefix + "command -v node >/dev/null 2>&1 && command -v npm >/dev/null 2>&1 && command -v gemini >/dev/null 2>&1 && command -v gemini-api >/dev/null 2>&1 && command -v git >/dev/null 2>&1 && command -v gh >/dev/null 2>&1 && command -v ssh >/dev/null 2>&1 && command -v python3 >/dev/null 2>&1 && command -v cmake >/dev/null 2>&1 && command -v cc >/dev/null 2>&1 && command -v make >/dev/null 2>&1",
                    direct = true,
                    onOutput = { chunk -> app.appendTerminalLog(chunk) }
                )
                if (check == 0) {
                    app.completeSetup()
                    app.appendTerminalLog("Todas as ferramentas já estavam instaladas.\n")
                } else {
                    app.setSetupStage("base", "Instalando o ambiente completo", startPercent = 22)
                    val script = context.assets.open("install-gemini-tools.sh").bufferedReader().use { it.readText() }
                    val installCode = runPrCli(
                        app, loginPrefix + script, direct = true,
                        onOutput = { chunk -> handleInstallOutput(app, chunk) }
                    )
                    if (installCode != 0) throw IllegalStateException("A preparação terminou com código $installCode.")
                    app.completeSetup()
                }
                app.syncGeminiKeyToDebian()
                notice = "Ambiente completo pronto. A chave da API pode ser configurada em Configurações."
            } catch (error: Exception) {
                app.failSetup(error.message ?: error.javaClass.simpleName)
                notice = "A preparação falhou: ${error.message}"
            } finally {
                environmentBusy = false
            }
        }
    }

    LaunchedEffect(Unit) {
        if (SecureApiKeyStore.hasKey(context)) {
            apiKeySaved = true
            app.syncGeminiKeyToDebian()
            SecureApiKeyStore.get(context)?.let { refreshModels(it) }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Column(
                    modifier = Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Gemini CLI Mobile", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Button(onClick = { createNewChat(); scope.launch { drawerState.close() }
}, modifier = Modifier.fillMaxWidth()) {
                        Text("＋  Novo chat")
                    }
                    NavigationDrawerItem(
                        label = { Text("⚙  Configurações") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            settingsDialogOpen = true
                        }
                    )
NavigationDrawerItem(
                        label = { Text("⌁  Execução do Terminal em Tempo Real") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
context.startActivity(Intent(context, InstallationLogActivity::class.java))
                        }
                    )
                    NavigationDrawerItem(
                        label = { Text("Terminal Linux") },
                        selected = false,
                        onClick = { scope.launch { drawerState.close() }
openTerminal() }
                    )
                    NavigationDrawerItem(
                        label = { Text("Gemini CLI") },
                        selected = false,
                        onClick = { scope.launch { drawerState.close() }
openTerminal("gemini") }
                    )
                    NavigationDrawerItem(
                        label = { Text("Gemini API CLI") },
                        selected = false,
                        onClick = { scope.launch { drawerState.close() }
openTerminal("gemini-api") }
                    )
                    Text("Conversas", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
                    conversations.sortedByDescending { it.updatedAt }.forEach { conversation ->
                        NavigationDrawerItem(
                            label = { Text(conversation.title.ifBlank { "Nova conversa" }, maxLines = 1) },
                            selected = conversation.id == activeConversationId,
                            onClick = {
                                activeConversationId = conversation.id
                                scope.launch { drawerState.close() }
}
                        )
                    }
                }
            }
        },
        gesturesEnabled = true
    ) {
        Column(
            modifier = Modifier.fillMaxSize().imePadding().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = { scope.launch { drawerState.open() } }) { Text("☰") }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Gemini CLI Mobile", fontWeight = FontWeight.Bold)
                    Text(
                        if (apiKeySaved) "Conectado à Gemini API" else "Configure sua chave para conversar",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { createNewChat() }) { Text("＋") }
                TextButton(onClick = { settingsDialogOpen = true }) { Text("⚙") }
            }

            if (!app.environmentPrepared) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Ambiente e ferramentas", fontWeight = FontWeight.SemiBold)
                            Text("${app.setupPercent}%", fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(
                            progress = { app.setupPercent / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(app.setupCurrentStep, style = MaterialTheme.typography.bodySmall)
                        Text(
                            "${app.setupTasks.count { it.status == "completed" }} de ${app.setupTasks.size} etapas concluídas • faltam ${app.setupTasks.count { it.status != "completed" }}",
                            style = MaterialTheme.typography.labelSmall
                        )
                        if (app.setupTasks.any { it.status != "completed" }) {
                            Text(
                                app.setupTasks.filter { it.status != "completed" }.joinToString(" • ") { it.title },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (app.setupError.isNotBlank()) Text(app.setupError, color = MaterialTheme.colorScheme.error)
                        Button(
                            onClick = { prepareEnvironment() },
                            enabled = !environmentBusy && app.bootstrapSucceeded,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (environmentBusy) CircularProgressIndicator(modifier = Modifier.size(18.dp))
                            else Text("Preparar ambiente e instalar tudo")
                        }
                    }
                }
            } else if (app.environmentPrepared) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Ambiente completo e pronto", fontWeight = FontWeight.SemiBold)
                            Text("100%", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        LinearProgressIndicator(progress = { 1f }, modifier = Modifier.fillMaxWidth())
                        Text("Debian • Git/GitHub CLI • Node.js • Gemini CLI • Gemini API CLI", style = MaterialTheme.typography.labelSmall)
                    }
                }
            } else if (app.setupIsRunning || app.setupPercent in 1..99) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(app.setupCurrentStep, style = MaterialTheme.typography.bodySmall)
                            Text("${app.setupPercent}%", fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(progress = { app.setupPercent / 100f }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box {
                    OutlinedButton(onClick = { modelMenuOpen = true }, enabled = availableModels.isNotEmpty()) {
                        Text("Modelo: $selectedModel  ▾", maxLines = 1)
                    }
                    DropdownMenu(expanded = modelMenuOpen, onDismissRequest = { modelMenuOpen = false }) {
                        availableModels.forEach { model ->
                            DropdownMenuItem(
                                text = { Text(model) },
                                onClick = {
                                    selectedModel = model
                                    modelMenuOpen = false
                                    if (!model.startsWith("gemini-2.5") && !model.startsWith("gemini-3")) {
                                        thinkingMode = false
                                    }
                                }
                            )
                        }
                    }
                }
                Text(modelStatus, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }

            val listState = rememberLazyListState()
            LaunchedEffect(activeConversation.messages.size, sending) {
                if (activeConversation.messages.isNotEmpty()) {
                    listState.animateScrollToItem(activeConversation.messages.size - 1)
                }
            }
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (activeConversation.messages.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Olá! Como posso ajudar?", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("Envie uma mensagem ou anexe imagens, vídeos, áudio e documentos.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (!apiKeySaved) {
                                OutlinedButton(onClick = { settingsDialogOpen = true }) { Text("Abrir configurações") }
                            }
                        }
                    }
                }
                items(activeConversation.messages) { message ->
                    val isUser = message.role == "user"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                    ) {
                        Card(
                            modifier = Modifier.fillMaxWidth(0.92f),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isUser) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(if (isUser) "Você" else "Gemini", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                if (message.text.isNotBlank()) Text(message.text)
                                message.attachmentNames.forEach { Text("📎 $it", style = MaterialTheme.typography.bodySmall) }
                                if (message.text.isBlank() && message.attachmentNames.isEmpty()) Text("Mensagem vazia")
                            }
                        }
                    }
                }
                if (sending) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(sendStatus.ifBlank { "O Gemini está pensando..." }, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (pendingFiles.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            pendingFiles.forEach { file ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "📎 ${file.displayName}",
                                        modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1
                                    )
                                    TextButton(
                                        onClick = { pendingFiles = pendingFiles.filterNot { it.uri == file.uri } },
                                        enabled = !sending
                                    ) { Text("×") }
                                }
                            }
                        }
                    }

                    if (thinkingMode) {
                        Text(
                            "◉ Pensar mais ativado",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Box(modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp, max = 124.dp)) {
                        if (composer.isEmpty()) {
                            Text(
                                "Digite uma mensagem...",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        BasicTextField(
                            value = composer,
                            onValueChange = { composer = it },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp, max = 124.dp),
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            enabled = !sending
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            TextButton(
                                onClick = { attachmentMenuOpen = true },
                                enabled = !sending
                            ) {
                                Text("＋", fontSize = 30.sp, fontWeight = FontWeight.Light)
                            }
                            DropdownMenu(
                                expanded = attachmentMenuOpen,
                                onDismissRequest = { attachmentMenuOpen = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("📷  Câmera") },
                                    onClick = {
                                        attachmentMenuOpen = false
                                        cameraPicker.launch(null)
                                    },
                                    enabled = !sending
                                )
                                DropdownMenuItem(
                                    text = { Text("▧  Fotos") },
                                    onClick = {
                                        attachmentMenuOpen = false
                                        photosPicker.launch(arrayOf("image/*"))
                                    },
                                    enabled = !sending
                                )
                                DropdownMenuItem(
                                    text = { Text("📎  Arquivos") },
                                    onClick = {
                                        attachmentMenuOpen = false
                                        filePicker.launch(arrayOf("*/*"))
                                    },
                                    enabled = !sending
                                )
                                DropdownMenuItem(
                                    text = { Text("◈  Plugins") },
                                    onClick = {
                                        attachmentMenuOpen = false
                                        pluginDialogOpen = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(if (thinkingMode) "✓  Pensar mais" else "◉  Pensar mais")
                                    },
                                    onClick = {
                                        thinkingMode = !thinkingMode
                                        attachmentMenuOpen = false
                                    },
                                    enabled = selectedModel.startsWith("gemini-2.5") ||
                                        selectedModel.startsWith("gemini-3")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        TextButton(
                            onClick = {
                                val permission = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
                                if (permission == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                    startSpeechRecognition()
                                } else {
                                    microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            enabled = !sending
                        ) {
                            Text("🎙", fontSize = 22.sp)
                        }

                        Button(
                            onClick = { sendMessage() },
                            modifier = Modifier.size(46.dp),
                            shape = CircleShape,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                            enabled = !sending && (composer.isNotBlank() || pendingFiles.isNotEmpty())
                        ) {
                            Text(if (sending) "…" else "↑", fontSize = 24.sp)
                        }
                    }
                }
            }

            if (notice.isNotBlank()) {
                Text(
                    notice,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (settingsDialogOpen) {
        AlertDialog(
            onDismissRequest = { settingsDialogOpen = false },
            title = { Text("Configurações") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Tela e aparência", fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Tela cheia imersiva")
                            Text(
                                "Oculta a barra de status e a navegação para aproveitar toda a tela.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = immersiveFullscreen,
                            onCheckedChange = { enabled ->
                                immersiveFullscreen = enabled
                                UiPreferences.setImmersiveEnabled(context, enabled)
                                (context as? ComponentActivity)?.let { UiPreferences.applyTo(it) }
                            }
                        )
                    }
                    androidx.compose.material3.HorizontalDivider()
                    Text("Conta e conexão", fontWeight = FontWeight.SemiBold)
                    Text(
                        if (apiKeySaved) "Chave da Gemini API configurada e protegida neste dispositivo."
                        else "Nenhuma chave da Gemini API configurada.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            settingsDialogOpen = false
                            apiKeyInput = ""
                            keyDialogOpen = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (apiKeySaved) "Gerenciar chave da API" else "Adicionar chave da API")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { settingsDialogOpen = false }) { Text("Concluir") }
            }
        )
    }

    if (pluginDialogOpen) {
        AlertDialog(
            onDismissRequest = { pluginDialogOpen = false },
            title = { Text("Plugins e ferramentas") },
            text = {
                Text(
                    "As ferramentas de programação ficam no menu lateral: Terminal Linux, GitHub CLI e Gemini CLI. " +
                        "Plugins externos para uso direto dentro das mensagens ainda não estão conectados."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pluginDialogOpen = false
                        openTerminal("gh")
                    }
                ) { Text("Abrir GitHub CLI") }
            },
            dismissButton = {
                TextButton(onClick = { pluginDialogOpen = false }) { Text("Fechar") }
            }
        )
    }

    if (keyDialogOpen) {
        AlertDialog(
            onDismissRequest = { if (!keySaving) keyDialogOpen = false },
            title = { Text("Chave da Gemini API") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (apiKeySaved) "Há uma chave salva com criptografia do Android. Digite uma nova apenas para substituí-la."
                        else "Cole sua chave da API. Ela será salva protegida pelo Android e configurada no ambiente do terminal sem exibir o valor nos registros."
                    )
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("API key") },
                        placeholder = { Text("AIza...") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    TextButton(onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/app/apikey")))
                    }) { Text("Criar/consultar chave no Google AI Studio") }
                    if (apiKeySaved) {
                        TextButton(onClick = {
                            SecureApiKeyStore.clear(context)
                            apiKeySaved = false
                            availableModels = emptyList()
                            modelStatus = "Adicione uma chave para carregar os modelos"
                            app.removeGeminiKeyFromDebian()
                            app.appendTerminalLog("\n[API KEY] Chave removida do armazenamento local e do terminal.\n")
                        }) { Text("Remover chave salva") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { saveApiKey() }, enabled = !keySaving && apiKeyInput.isNotBlank()) {
                    Text(if (keySaving) "Salvando..." else "Salvar chave")
                }
            },
            dismissButton = {
                TextButton(onClick = { keyDialogOpen = false }) { Text("Fechar") }
            }
        )
    }
}

private fun describeFile(context: android.content.Context, uri: Uri): PendingChatFile? {
    val mimeType = context.contentResolver.getType(uri) ?: "application/octet-stream"
    var name = "Arquivo"
    var size = -1L
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
        if (cursor.moveToFirst()) {
            if (nameIndex >= 0) name = cursor.getString(nameIndex) ?: name
            if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
        }
    }
    if (size <= 0L) return null
    return PendingChatFile(uri, name, mimeType, size)
}

private fun handleInstallOutput(app: GeminiMobileApp, chunk: String) {
    val lines = chunk.split("\n")
    lines.forEach { rawLine ->
        val line = rawLine.trimEnd('\r')
        if (line.startsWith("__GEMINI_INSTALL_PROGRESS__|")) {
            val parts = line.split("|", limit = 4)
            if (parts.size == 4) {
                val percent = parts[1].toIntOrNull() ?: 0
                app.completeSetupStep(percent, parts[2], parts[3])
                app.appendTerminalLog(">>> [$percent%] ${parts[3]}\n")
            }
        } else if (line.isNotBlank()) {
            app.appendTerminalLog(line + "\n")
        }
    }
}

private suspend fun runPrCli(
    app: GeminiMobileApp,
    args: List<String>,
    direct: Boolean,
    onOutput: (String) -> Unit
): Int = withContext(Dispatchers.IO) {
    val launcher = ProotLauncher(app)
    val session = (if (direct) launcher.startCustomSession(args, rows = 30, cols = 100)
    else launcher.runCommand(args, rows = 30, cols = 100))
        ?: throw IllegalStateException("Não foi possível iniciar a sessão PRoot.")
    val buffer = ByteArray(8192)
    try {
        while (true) {
            val count = session.read(buffer)
            if (count < 0) break
            if (count > 0) {
                val chunk = String(buffer, 0, count, Charsets.UTF_8)
                withContext(Dispatchers.Main.immediate) { onOutput(chunk) }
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
    return File(app.prefixDir, "var/lib/pr/containers/debian/rootfs").isDirectory ||
        File(app.prefixDir, "var/lib/pr/installed-rootfs/debian").isDirectory
}

const val EXTRA_COMMAND = "com.geminiclimobile.extra.COMMAND"
