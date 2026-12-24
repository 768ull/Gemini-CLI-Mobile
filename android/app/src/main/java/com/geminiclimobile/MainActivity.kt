package com.geminiclimobile

import android.Manifest
import android.content.Intent
import android.content.ClipboardManager
import android.content.ClipData
import android.widget.Toast
import android.content.Context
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
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.Brush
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
        val accent = Color(UiPreferences.getAccentColor(this))
        val appColorScheme = when (UiPreferences.getTheme(this)) {
            "light" -> androidx.compose.material3.lightColorScheme(
                primary = accent,
                onPrimary = Color.White,
                primaryContainer = Color(0xFFEDE9FE),
                onPrimaryContainer = Color(0xFF2E1065),
                secondary = accent,
                background = Color(0xFFF8FAFC),
                surface = Color(0xFFFFFFFF),
                surfaceVariant = Color(0xFFF1F5F9),
                onSurface = Color(0xFF0F172A),
                onSurfaceVariant = Color(0xFF475569),
                outline = Color(0xFFCBD5E1)
            )
            "oled" -> androidx.compose.material3.darkColorScheme(
                primary = accent,
                onPrimary = Color.White,
                primaryContainer = Color(0xFF30254A),
                onPrimaryContainer = Color(0xFFF0E5FF),
                secondary = accent,
                background = Color(0xFF000000),
                surface = Color(0xFF060608),
                surfaceVariant = Color(0xFF101116),
                onSurface = Color(0xFFF8FAFC),
                onSurfaceVariant = Color(0xFFB4B8C2),
                outline = Color(0xFF24242C)
            )
            else -> androidx.compose.material3.darkColorScheme(
                primary = accent,
                onPrimary = Color.White,
                primaryContainer = Color(0xFF30254A),
                onPrimaryContainer = Color(0xFFF0E5FF),
                secondary = accent,
                background = Color(0xFF0D0F14),
                surface = Color(0xFF14171F),
                surfaceVariant = Color(0xFF1B1F2A),
                onSurface = Color(0xFFF1F5F9),
                onSurfaceVariant = Color(0xFF9CA3AF),
                outline = Color(0xFF282E3D)
            )
        }
        setContent {
            MaterialTheme(colorScheme = appColorScheme) {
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
    var temporaryChat by remember { mutableStateOf(false) }
    var temporaryConversation by remember { mutableStateOf<ChatConversation?>(null) }
    var selectedModel by remember { mutableStateOf("gemini-4-hydrogen") }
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
    var settingsPageOpen by remember { mutableStateOf(false) }
    var libraryPageOpen by remember { mutableStateOf(false) }
    var personalizePageOpen by remember { mutableStateOf(false) }
    var drawerSearchOpen by remember { mutableStateOf(false) }
    var drawerSearchText by remember { mutableStateOf("") }
    var librarySearch by remember { mutableStateOf("") }
    var libraryFilter by remember { mutableStateOf("all") }
    var showHiddenChats by remember { mutableStateOf(false) }
    var clearHistoryConfirm by remember { mutableStateOf(false) }
    var voiceListening by remember { mutableStateOf(false) }
    var voiceStatus by remember { mutableStateOf("Ouvindo sua voz...") }
    var voiceBaseComposer by remember { mutableStateOf("") }
    var renameTargetId by remember { mutableStateOf<String?>(null) }
    var renameChatTitle by remember { mutableStateOf("") }
    var deleteTargetId by remember { mutableStateOf<String?>(null) }
    var browserPromptPending by remember { mutableStateOf("") }
    var browserContextForSend by remember { mutableStateOf("") }
    var autoSendAfterBrowser by remember { mutableStateOf(false) }
    var keySettingsStatus by remember { mutableStateOf("") }
    var buttonScale by remember { mutableStateOf(UiPreferences.getButtonScale(context)) }
    var immersiveFullscreen by remember { mutableStateOf(UiPreferences.isImmersiveEnabled(context)) }
    var thinkingMode by remember { mutableStateOf(false) }
    var researchMode by remember { mutableStateOf("normal") }
    var webSearchEnabled by remember { mutableStateOf(false) }
    var deepResearchEnabled by remember { mutableStateOf(false) }
    var apiKeyInput by remember { mutableStateOf("") }
    var apiKeySaved by remember { mutableStateOf(SecureApiKeyStore.hasKey(context)) }
    var keySaving by remember { mutableStateOf(false) }
    var cliApiKeyInput by remember { mutableStateOf("") }
    var cliApiKeySaved by remember { mutableStateOf(SecureCliApiKeyStore.hasKey(context)) }
    var cliApiKeySaving by remember { mutableStateOf(false) }
    var cliApiKeyStatus by remember { mutableStateOf("") }
    var speechRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    val activeConversation = if (temporaryChat) {
        temporaryConversation ?: ChatConversation()
    } else {
        conversations.firstOrNull { it.id == activeConversationId } ?: conversations.first()
    }

    fun saveConversations(updated: List<ChatConversation>) {
        conversations = updated.sortedWith(
            compareByDescending<ChatConversation> { it.pinned }
                .thenByDescending { it.updatedAt }
        )
        ChatHistoryStore.save(context, conversations)
    }

    fun updateConversation(conversation: ChatConversation, saveToLibrary: Boolean = !temporaryChat) {
        if (!saveToLibrary) {
            if (temporaryChat && temporaryConversation?.id == conversation.id) {
                temporaryConversation = conversation
            }
            return
        }
        val updated = conversations.map { if (it.id == conversation.id) conversation else it }
        saveConversations(updated)
    }

    fun updateSavedConversation(id: String, transform: (ChatConversation) -> ChatConversation) {
        val updated = conversations.map { conversation ->
            if (conversation.id == id) transform(conversation).copy(updatedAt = System.currentTimeMillis())
            else conversation
        }
        saveConversations(updated)
    }

    fun deleteSavedConversation(id: String) {
        val remaining = conversations.filterNot { it.id == id }
        if (remaining.isEmpty()) {
            val fresh = ChatConversation()
            saveConversations(listOf(fresh))
            activeConversationId = fresh.id
        } else {
            saveConversations(remaining)
            if (!temporaryChat && activeConversationId == id) activeConversationId = remaining.first().id
        }
    }

    fun shareSavedConversation(conversation: ChatConversation) {
        val text = buildString {
            append(conversation.title)
            append("\\n\\n")
            conversation.messages.forEach { message ->
                append(if (message.role == "model") "Gemini: " else "Você: ")
                append(message.text)
                if (message.attachmentNames.isNotEmpty()) {
                    append("\\nAnexos: ")
                    append(message.attachmentNames.joinToString(", "))
                }
                append("\\n\\n")
            }
        }.trim()
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, conversation.title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Compartilhar conversa"))
    }

    fun updateMessageReaction(messageIndex: Int, reaction: String) {
        val messages = activeConversation.messages.toMutableList()
        if (messageIndex !in messages.indices) return
        val message = messages[messageIndex]
        messages[messageIndex] = message.copy(reaction = if (message.reaction == reaction) null else reaction)
        updateConversation(activeConversation.copy(messages = messages, updatedAt = System.currentTimeMillis()))
    }

    fun copyMessageText(value: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Mensagem Gemini", value))
        Toast.makeText(context, "Mensagem copiada.", Toast.LENGTH_SHORT).show()
    }

    fun createNewChat(temporary: Boolean = false) {
        val newConversation = ChatConversation()
        temporaryChat = temporary
        temporaryConversation = if (temporary) newConversation else null
        if (!temporary) saveConversations(listOf(newConversation) + conversations)
        activeConversationId = newConversation.id
        settingsPageOpen = false
        libraryPageOpen = false
        personalizePageOpen = false
        composer = ""
        pendingFiles = emptyList()
        researchMode = "normal"
        webSearchEnabled = false
        deepResearchEnabled = false
        notice = if (temporary) "🕶️ Chat temporário: esta conversa não será salva na Biblioteca." else ""
    }

    fun openConversation(id: String) {
        temporaryChat = false
        temporaryConversation = null
        activeConversationId = id
        libraryPageOpen = false
        settingsPageOpen = false
        personalizePageOpen = false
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
                if (selectedModel !in models) {
                    selectedModel = listOf("gemini-4-hydrogen", "gemini-helium", "gemini-3.8-flash")
                        .firstOrNull { it in models } ?: models.firstOrNull() ?: "gemini-4-hydrogen"
                }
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
            keySettingsStatus = "Digite uma chave antes de salvar."
            return
        }
        keySaving = true
        try {
            SecureApiKeyStore.save(context, key)
            apiKeySaved = true
            app.appendTerminalLog("\\n[API KEY] Chave configurada exclusivamente para o chat nativo; valor ocultado e não enviado ao terminal.\\n")
            apiKeyInput = ""
            keySettingsStatus = "Chave salva com proteção do Android. Modelos sendo atualizados..."
            refreshModels(key)
        } catch (error: Exception) {
            keySettingsStatus = error.message ?: "Não foi possível salvar a chave."
        } finally {
            keySaving = false
        }
    }

    fun saveCliApiKey() {
        val key = cliApiKeyInput.trim()
        if (key.isBlank()) {
            cliApiKeyStatus = "Digite a chave exclusiva do Gemini CLI."
            return
        }
        cliApiKeySaving = true
        try {
            SecureCliApiKeyStore.save(context, key)
            cliApiKeySaved = true
            app.syncCliApiKeyToDebian()
            cliApiKeyInput = ""
            cliApiKeyStatus = "Chave do Gemini CLI salva separadamente e protegida pelo Android."
            app.appendTerminalLog("\\n[CLI API KEY] Chave própria do terminal salva; valor ocultado.\\n")
        } catch (error: Exception) {
            cliApiKeyStatus = error.message ?: "Não foi possível salvar a chave do Gemini CLI."
        } finally {
            cliApiKeySaving = false
        }
    }

    fun stopSpeechRecognition() {
        voiceStatus = "Finalizando reconhecimento..."
        runCatching { speechRecognizer?.stopListening() }
    }

    fun startSpeechRecognition() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            voiceListening = false
            notice = "O reconhecimento de voz não está disponível neste dispositivo."
            return
        }
        voiceBaseComposer = composer
        voiceListening = true
        voiceStatus = "Ouvindo sua voz..."
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer?.destroy()
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { voiceListening = true; voiceStatus = "Ouvindo sua voz..." }
            override fun onBeginningOfSpeech() { voiceListening = true; voiceStatus = "Ouvindo no chat..." }
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() { voiceStatus = "Convertendo fala em texto..." }
            override fun onError(error: Int) {
                voiceListening = false
                voiceStatus = ""
                notice = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "Não consegui reconhecer a fala."
                    SpeechRecognizer.ERROR_AUDIO -> "Falha ao capturar o áudio."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permita o acesso ao microfone."
                    SpeechRecognizer.ERROR_CLIENT -> "Ditado interrompido."
                    else -> "O reconhecimento de voz foi interrompido."
                }
            }
            override fun onResults(results: Bundle?) {
                val recognized = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (recognized.isNotBlank()) {
                    composer = listOf(voiceBaseComposer, recognized).filter { it.isNotBlank() }.joinToString(" ")
                    notice = "Voz convertida em mensagem."
                } else {
                    notice = "Nenhuma fala foi reconhecida."
                }
                voiceListening = false
                voiceStatus = ""
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (partial.isNotBlank()) composer = listOf(voiceBaseComposer, partial).filter { it.isNotBlank() }.joinToString(" ")
            }
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        runCatching { recognizer.startListening(intent) }.onFailure {
            voiceListening = false
            voiceStatus = ""
            notice = it.message ?: "Não foi possível iniciar o microfone."
        }
    }

    val microphonePermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startSpeechRecognition() else { voiceListening = false; notice = "Permissão de microfone negada." }
    }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
        val newFiles = uris.mapNotNull { uri -> describeFile(context, uri) }
        pendingFiles = (pendingFiles + newFiles).distinctBy { it.uri }.take(8)
        if (uris.isNotEmpty() && newFiles.isEmpty()) notice = "Não foi possível ler os arquivos selecionados."
    }

    val photosPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
        val newFiles = uris.mapNotNull { uri -> describeFile(context, uri) }
        pendingFiles = (pendingFiles + newFiles).distinctBy { it.uri }.take(8)
        if (uris.isNotEmpty() && newFiles.isEmpty()) notice = "Não foi possível carregar as fotos selecionadas."
    }

    val cameraPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            runCatching {
                val imageDirectory = File(context.filesDir, "chat-images").apply { mkdirs() }
                val imageFile = File(imageDirectory, "gemini-camera-${System.currentTimeMillis()}.jpg")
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

    val browserResearchLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val data = result.data
            val collected = data?.getStringExtra(WebResearchActivity.EXTRA_RESEARCH_CONTEXT).orEmpty()
            val sourceCount = data?.getIntExtra(WebResearchActivity.EXTRA_SOURCE_COUNT, 0) ?: 0
            if (collected.isNotBlank()) {
                browserContextForSend = collected
                composer = browserPromptPending
                browserPromptPending = ""
                researchMode = "normal"
                notice = "🌐 $sourceCount fonte(s) do navegador adicionada(s) à mensagem."
                autoSendAfterBrowser = true
            } else {
                notice = "O navegador não conseguiu coletar conteúdo. Tente outra pesquisa."
            }
        } else {
            notice = "Pesquisa pelo navegador cancelada."
        }
    }

    DisposableEffect(Unit) {
        onDispose { speechRecognizer?.cancel(); speechRecognizer?.destroy() }
    }

    fun sendMessage() {
        val prompt = composer.trim()
        if (prompt.isBlank() && pendingFiles.isEmpty()) return
        val apiKey = SecureApiKeyStore.get(context)
        if (apiKey.isNullOrBlank()) {
            settingsPageOpen = true
            keySettingsStatus = "Adicione sua chave da API nesta página para começar a conversar."
            return
        }
        if (sending) return

        if (researchMode == "browser" && browserContextForSend.isBlank()) {
            browserPromptPending = prompt
            browserResearchLauncher.launch(
                Intent(context, WebResearchActivity::class.java).putExtra(
                    WebResearchActivity.EXTRA_QUERY,
                    prompt
                )
            )
            return
        }

        val conversationBeforeSend = activeConversation
        val sendingConversationId = activeConversation.id
        val sendingIsTemporary = temporaryChat
        val useWebSearch = webSearchEnabled || researchMode == "browser"
        val useDeepResearch = deepResearchEnabled
        val webContextForRequest = browserContextForSend
        browserContextForSend = ""
        val userMessage = ChatMessage(
            role = "user",
            text = prompt,
            attachmentNames = pendingFiles.map { it.displayName },
            localAttachments = pendingFiles.map { file ->
                ChatLocalAttachment(
                    uri = file.uri.toString(),
                    displayName = file.displayName,
                    mimeType = file.mimeType
                )
            }
        )
        val withUser = conversationBeforeSend.copy(
            title = if (conversationBeforeSend.messages.isEmpty()) {
                prompt.take(44).ifBlank { pendingFiles.firstOrNull()?.displayName ?: "Nova conversa" }
            } else conversationBeforeSend.title,
            messages = conversationBeforeSend.messages + userMessage,
            updatedAt = System.currentTimeMillis()
        )
        updateConversation(withUser, saveToLibrary = !sendingIsTemporary)
        val outgoingFiles = pendingFiles
        composer = ""
        pendingFiles = emptyList()
        researchMode = "normal"
        webSearchEnabled = false
        deepResearchEnabled = false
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
                        thinkingMode = thinkingMode,
                        webSearch = useWebSearch,
                        deepResearch = useDeepResearch,
                        browserContext = webContextForRequest
                    ) { stage ->
                        sendStatus = stage
                    }
                }
                val current = conversations.firstOrNull { it.id == sendingConversationId } ?: withUser
                val updatedUser = current.messages.lastOrNull { it.role == "user" }?.copy(files = reply.uploadedFiles)
                val messages = current.messages.toMutableList()
                if (updatedUser != null && messages.isNotEmpty()) messages[messages.lastIndex] = updatedUser
                messages.add(ChatMessage(role = "model", text = reply.text))
                updateConversation(
                    current.copy(messages = messages, updatedAt = System.currentTimeMillis()),
                    saveToLibrary = !sendingIsTemporary
                )
                notice = ""
            } catch (error: Exception) {
                val message = error.message ?: "Ocorreu um erro ao conversar com o Gemini."
                val current = conversations.firstOrNull { it.id == activeConversationId } ?: withUser
                updateConversation(
                    current.copy(
                        messages = current.messages + ChatMessage(role = "model", text = "Não foi possível concluir a solicitação: $message"),
                        updatedAt = System.currentTimeMillis()
                    ),
                    saveToLibrary = !sendingIsTemporary
                )
            } finally {
                sending = false
                sendStatus = ""
            }
        }
    }


    LaunchedEffect(autoSendAfterBrowser) {
        if (autoSendAfterBrowser) {
            autoSendAfterBrowser = false
            sendMessage()
        }
    }

    LaunchedEffect(Unit) {
        if (SecureApiKeyStore.hasKey(context)) {
            apiKeySaved = true
            SecureApiKeyStore.get(context)?.let { refreshModels(it) }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(modifier = Modifier.width(288.dp)) {
                Column(
                    modifier = Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NativeBrandLogo(size = 42.dp)
                        Column(modifier = Modifier.weight(1f).padding(start = 11.dp)) {
                            Text("Gemini CLI Mobile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Mobile · Android nativo", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { drawerSearchOpen = !drawerSearchOpen; drawerSearchText = "" }) {
                            Text(if (drawerSearchOpen) "✕" else "⌕", fontSize = 21.sp)
                        }
                        TextButton(onClick = { scope.launch { drawerState.close() } }) { Text("×", fontSize = 23.sp) }
                    }
                    if (drawerSearchOpen) {
                        OutlinedTextField(
                            value = drawerSearchText,
                            onValueChange = { drawerSearchText = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("🔎 Buscar conversas") },
                            singleLine = true
                        )
                    }
                    Button(
                        onClick = {
                            createNewChat()
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) { Text("＋   Nova conversa", fontWeight = FontWeight.SemiBold) }

                    Text(
                        "ESPAÇO",
                        modifier = Modifier.padding(start = 12.dp, top = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                    NativeDrawerItem(
                        label = { Text("💬  Chat nativo") },
                        selected = !libraryPageOpen && !personalizePageOpen && !settingsPageOpen,
                        onClick = {
                            temporaryChat = false
                            temporaryConversation = null
                            libraryPageOpen = false
                            personalizePageOpen = false
                            settingsPageOpen = false
                            scope.launch { drawerState.close() }
                        }
                    )
                    NativeDrawerItem(
                        label = { Text("📚  Biblioteca") },
                        selected = libraryPageOpen,
                        onClick = {
                            temporaryChat = false
                            temporaryConversation = null
                            libraryPageOpen = true
                            settingsPageOpen = false
                            personalizePageOpen = false
                            scope.launch { drawerState.close() }
                        }
                    )
                    NativeDrawerItem(
                        label = { Text("🎨  Personalizar") },
                        selected = personalizePageOpen,
                        onClick = {
                            personalizePageOpen = true
                            libraryPageOpen = false
                            settingsPageOpen = false
                            scope.launch { drawerState.close() }
                        }
                    )

                    Row(modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 10.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (showHiddenChats) "CONVERSAS OCULTAS" else "CONVERSAS RECENTES", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(onClick = { showHiddenChats = !showHiddenChats }) { Text(if (showHiddenChats) "Recentes" else "Ocultas", style = MaterialTheme.typography.labelSmall) }
                    }
                    conversations
                        .filter { it.hidden == showHiddenChats }
                        .sortedWith(
                            compareByDescending<ChatConversation> { it.pinned }
                                .thenByDescending { it.updatedAt }
                        )
                        .filter {
                            drawerSearchText.isBlank() ||
                                it.title.contains(drawerSearchText, ignoreCase = true) ||
                                it.messages.lastOrNull()?.text.orEmpty().contains(drawerSearchText, ignoreCase = true)
                        }
                        .forEach { conversation ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                NativeDrawerItem(
                                    modifier = Modifier.weight(1f),
                                    label = {
                                        Text(
                                            (if (conversation.pinned) "📌 " else "💬 ") +
                                                conversation.title.ifBlank { "Nova conversa" },
                                            maxLines = 1
                                        )
                                    },
                                    selected = !temporaryChat && conversation.id == activeConversationId,
                                    onClick = {
                                        openConversation(conversation.id)
                                        scope.launch { drawerState.close() }
                                    }
                                )
                                ChatActionsMenu(
                                    conversation = conversation,
                                    onPin = { updateSavedConversation(conversation.id) { it.copy(pinned = !it.pinned) } },
                                    onHide = {
                                        updateSavedConversation(conversation.id) { it.copy(hidden = true) }
                                        notice = "Conversa ocultada. Encontre-a em Biblioteca > Ocultas."
                                    },
                                    onRename = {
                                        renameTargetId = conversation.id
                                        renameChatTitle = conversation.title
                                    },
                                    onShare = { shareSavedConversation(conversation) },
                                    onDelete = { deleteTargetId = conversation.id }
                                )
                            }
                        }

                    androidx.compose.material3.HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Text(
                        "AMBIENTE & CLI",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 12.dp, top = 2.dp)
                    )
                    NativeDrawerItem(
                        label = { Text("🖥️  Execução do Terminal em Tempo Real") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            context.startActivity(Intent(context, InstallationLogActivity::class.java))
                        }
                    )
                    NativeDrawerItem(
                        label = { Text("🐧  Terminal Linux") },
                        selected = false,
                        onClick = { scope.launch { drawerState.close() }; openTerminal() }
                    )
                    NativeDrawerItem(
                        label = { Text("💎  Gemini CLI") },
                        selected = false,
                        onClick = { scope.launch { drawerState.close() }; openTerminal("gemini") }
                    )
                    NativeDrawerItem(
                        label = { Text("🔌  Gemini API CLI") },
                        selected = false,
                        onClick = { scope.launch { drawerState.close() }; openTerminal("gemini-api") }
                    )

                    androidx.compose.material3.HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    NativeDrawerItem(
                        label = { Text("⚙️  Configurações") },
                        selected = settingsPageOpen,
                        onClick = {
                            settingsPageOpen = true
                            libraryPageOpen = false
                            personalizePageOpen = false
                            scope.launch { drawerState.close() }
                        }
                    )
                    NativeDrawerItem(
                        label = { Text("✨  Fazer upgrade") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://one.google.com/about/google-ai-plans/"))
                            )
                        }
                    )
                    NativeDrawerItem(
                        label = { Text("⬆️  Atualizar APK") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/768ull/Gemini-CLI-Mobile/releases"))
                            )
                        }
                    )
                }
            }
        },
        gesturesEnabled = true
    ) {
        Column(
            modifier = Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NativePageHeader(
                title = when {
                    libraryPageOpen -> "📚 Biblioteca"
                    personalizePageOpen -> "🎨 Personalizar"
                    settingsPageOpen -> "⚙️ Configurações"
                    else -> "Gemini CLI Mobile"
                },
                buttonScale = buttonScale,
                onBack = { libraryPageOpen = false; personalizePageOpen = false; settingsPageOpen = false },
                onMenu = { scope.launch { drawerState.open() } },
                onTerminal = { openTerminal() },
                onNewChat = { createNewChat() },
                onCycleTheme = {
                    val current = UiPreferences.getTheme(context)
                    val next = when (current) { "dark" -> "oled"; "oled" -> "light"; else -> "dark" }
                    UiPreferences.setTheme(context, next)
                    (context as? ComponentActivity)?.recreate()
                },
                showBack = libraryPageOpen || personalizePageOpen || settingsPageOpen,
                subtitle = if (libraryPageOpen || personalizePageOpen || settingsPageOpen) "Mobile · Android nativo" else "",
                modelSelector = {
                    if (!libraryPageOpen && !personalizePageOpen && !settingsPageOpen) {
                        Box {
                            TextButton(
                                onClick = { modelMenuOpen = true },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                                modifier = Modifier.height(24.dp)
                            ) {
                                Text(
                                    when (selectedModel) {
                                        "gemini-4-hydrogen" -> "💧 Gemini 4 Hydrogen ▾"
                                        "gemini-helium" -> "🫧 Gemini Helium ▾"
                                        else -> "$selectedModel ▾"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1
                                )
                            }
                            DropdownMenu(expanded = modelMenuOpen, onDismissRequest = { modelMenuOpen = false }) {
                                (availableModels.ifEmpty { listOf(selectedModel) }).distinct().forEach { model ->
                                    DropdownMenuItem(
                                        text = { Text(if (model == "gemini-4-hydrogen") "💧 Gemini 4 Hydrogen" else if (model == "gemini-helium") "🫧 Gemini Helium" else "🤖 $model") },
                                        onClick = {
                                            selectedModel = model
                                            modelMenuOpen = false
                                            if (!model.startsWith("gemini-2.5") && !model.startsWith("gemini-3")) thinkingMode = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            )
            if (libraryPageOpen) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = librarySearch,
                        onValueChange = { librarySearch = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("🔎 Buscar conversas") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("all" to "Todas", "pinned" to "Fixadas", "hidden" to "Ocultas").forEach { (key, label) ->
                            val selected = libraryFilter == key
                            TextButton(
                                onClick = { libraryFilter = key },
                                shape = RoundedCornerShape(20.dp),
                                colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                                    contentColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            ) { Text(if (selected) "● $label" else label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal) }
                        }
                    }
                    val libraryMatches = conversations
                        .filter { conversation -> when (libraryFilter) {
                            "pinned" -> conversation.pinned && !conversation.hidden
                            "hidden" -> conversation.hidden
                            else -> !conversation.hidden
                        } }
                        .sortedWith(
                            compareByDescending<ChatConversation> { it.pinned }
                                .thenByDescending { it.updatedAt }
                        )
                        .filter {
                            librarySearch.isBlank() ||
                                it.title.contains(librarySearch, ignoreCase = true) ||
                                it.messages.any { message -> message.text.contains(librarySearch, ignoreCase = true) }
                        }
                    if (libraryMatches.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("📭 Nenhuma conversa encontrada.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(libraryMatches) { conversation ->
                                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(
                                            onClick = { openConversation(conversation.id) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                Text(
                                                    (if (conversation.pinned) "📌 " else "💬 ") +
                                                        conversation.title.ifBlank { "Nova conversa" },
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    conversation.messages.lastOrNull()?.text.orEmpty().ifBlank { "Sem mensagens" },
                                                    maxLines = 2,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        ChatActionsMenu(
                                            conversation = conversation,
                                            onPin = { updateSavedConversation(conversation.id) { it.copy(pinned = !it.pinned) } },
                                            onHide = { updateSavedConversation(conversation.id) { it.copy(hidden = !it.hidden) } },
                                            onRename = {
                                                renameTargetId = conversation.id
                                                renameChatTitle = conversation.title
                                            },
                                            onShare = { shareSavedConversation(conversation) },
                                            onDelete = { deleteTargetId = conversation.id }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (personalizePageOpen) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Cor de destaque", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Escolha a cor dos botões e dos elementos interativos.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AccentChoiceGrid(selected = UiPreferences.getAccentName(context), onSelected = { key -> UiPreferences.setAccentName(context, key); (context as? ComponentActivity)?.recreate() })
                        }
                    }
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Tema de fundo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            ThemeChoiceRow(selected = UiPreferences.getTheme(context), onSelected = { key -> UiPreferences.setTheme(context, key); (context as? ComponentActivity)?.recreate() })
                        }
                    }
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Aparência (UiPreferences)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Tela cheia imersiva", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text("Oculta as barras do sistema no Android.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = immersiveFullscreen, onCheckedChange = { enabled -> immersiveFullscreen = enabled; UiPreferences.setImmersiveEnabled(context, enabled); (context as? ComponentActivity)?.let { UiPreferences.applyTo(it) } })
                            }
                            androidx.compose.material3.HorizontalDivider()
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Tamanho dos botões", fontWeight = FontWeight.Medium)
                                Text("${(buttonScale * 100).toInt()}%", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                            }
                            Slider(value = buttonScale, onValueChange = { value -> buttonScale = value; UiPreferences.setButtonScale(context, value) }, valueRange = 0.85f..1.25f, steps = 7)
                            Text("Ajuste entre pequeno e grande para adaptar os controles à tela.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else if (settingsPageOpen) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {

                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Aparência e cor da interface", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Tema de fundo", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            ThemeChoiceRow(selected = UiPreferences.getTheme(context), onSelected = { key -> UiPreferences.setTheme(context, key); (context as? ComponentActivity)?.recreate() })
                            Text("Cor de destaque", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AccentChoiceGrid(selected = UiPreferences.getAccentName(context), onSelected = { key -> UiPreferences.setAccentName(context, key); (context as? ComponentActivity)?.recreate() })
                            androidx.compose.material3.HorizontalDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Tela cheia imersiva")
                                    Text(
                                        "Oculta a barra de status e a navegação do Android.",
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
                            Text("Tamanho dos botões", fontWeight = FontWeight.SemiBold)
                            Text(
                                when {
                                    buttonScale < 0.91f -> "Pequeno"
                                    buttonScale > 1.14f -> "Grande"
                                    else -> "Médio"
                                },
                                color = MaterialTheme.colorScheme.primary
                            )
                            Slider(
                                value = buttonScale,
                                onValueChange = { value ->
                                    buttonScale = value
                                    UiPreferences.setButtonScale(context, value)
                                },
                                valueRange = 0.8f..1.3f,
                                steps = 4
                            )
                        }
                    }

                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Gemini API", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (apiKeySaved) "Chave protegida neste dispositivo e usada somente pelo chat nativo. Ela não é copiada para o terminal."
                                else "Necessária para conversar no chat nativo. O Gemini CLI usa uma autenticação independente no terminal.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = apiKeyInput,
                                onValueChange = { apiKeyInput = it; keySettingsStatus = "" },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(if (apiKeySaved) "Substituir chave da API" else "Chave da API") },
                                placeholder = { Text("Cole sua chave aqui") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true
                            )
                            TextButton(
                                onClick = {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/app/apikey")))
                                }
                            ) { Text("🌐  Obter chave no Google AI Studio") }
                            Button(
                                onClick = { saveApiKey() },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = apiKeyInput.isNotBlank() && !keySaving
                            ) {
                                Text(if (keySaving) "Salvando..." else if (apiKeySaved) "Atualizar chave" else "Salvar chave")
                            }
                            if (apiKeySaved) {
                                TextButton(
                                    onClick = {
                                        SecureApiKeyStore.clear(context)
                                        apiKeySaved = false
                                        apiKeyInput = ""
                                        availableModels = emptyList()
                                        modelStatus = "Adicione uma chave para carregar os modelos"
                                        keySettingsStatus = "Chave removida."
                                        app.appendTerminalLog("\\n[API KEY] Chave removida do armazenamento do chat nativo. A autenticação do terminal permanece independente.\\n")
                                    }
                                ) { Text("Remover chave salva") }
                            }
                            if (keySettingsStatus.isNotBlank()) {
                                Text(keySettingsStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }

                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Segunda chave de API — Gemini CLI", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (cliApiKeySaved) "Chave exclusiva do Gemini CLI salva e protegida pelo Android. A chave do chat nativo permanece separada."
                                else "Cadastre uma segunda chave de API somente para o Gemini CLI. Ela não é a chave do chat nativo, não altera aquela chave e não é compartilhada com o chat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = cliApiKeyInput,
                                onValueChange = { cliApiKeyInput = it; cliApiKeyStatus = "" },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(if (cliApiKeySaved) "Substituir chave do terminal" else "Chave da API do terminal") },
                                placeholder = { Text("Cole a chave exclusiva do Gemini CLI") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true
                            )
                            TextButton(
                                onClick = {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/app/apikey")))
                                }
                            ) { Text("🌐  Gerar uma chave separada no Google AI Studio") }
                            Button(
                                onClick = { saveCliApiKey() },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = cliApiKeyInput.isNotBlank() && !cliApiKeySaving
                            ) {
                                Text(if (cliApiKeySaving) "Salvando..." else if (cliApiKeySaved) "Atualizar chave do terminal" else "Salvar chave do terminal")
                            }
                            if (cliApiKeySaved) {
                                Button(
                                    onClick = { openTerminal("gemini-key") },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("🔑  Abrir Gemini CLI usando a chave salva")
                                }
                                TextButton(
                                    onClick = {
                                        SecureCliApiKeyStore.clear(context)
                                        app.removeCliApiKeyFromDebian()
                                        cliApiKeySaved = false
                                        cliApiKeyInput = ""
                                        cliApiKeyStatus = "Chave exclusiva do terminal removida."
                                        app.appendTerminalLog("\\n[CLI API KEY] Chave própria do Gemini CLI removida.\\n")
                                    }
                                ) { Text("Remover chave do terminal") }
                            }
                            if (cliApiKeyStatus.isNotBlank()) {
                                Text(cliApiKeyStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }

                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Login Google opcional do Gemini CLI", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Como alternativa à chave exclusiva cadastrada acima, você também pode usar o login da sua conta Google. Esse login não usa nem modifica a chave do chat nativo.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { openTerminal("gemini") },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("🔐  Entrar com conta Google no Gemini CLI")
                            }
                        }
                    }
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Limpar histórico local", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                                Text("Apaga todas as conversas salvas neste dispositivo.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { clearHistoryConfirm = true }) { Text("Limpar", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            } else {
            // Cabeçalho compartilhado NativePageHeader acima.


            if (temporaryChat) {
                Text(
                    "🕶️  Chat temporário • não será salvo na Biblioteca",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                )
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
                            modifier = Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(11.dp)
                        ) {
                            NativeBrandLogo(size = 72.dp)
                            Text(
                                "Olá!",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "O que você está pensando?",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                "Converse com o Gemini, use ferramentas Linux e continue seus projetos em um só lugar.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth(0.9f),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            if (!apiKeySaved) {
                                OutlinedButton(
                                    onClick = { settingsPageOpen = true },
                                    shape = RoundedCornerShape(22.dp)
                                ) { Text("🔑  Configurar conexão") }
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    "COMECE POR AQUI",
                                    modifier = Modifier.padding(start = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Card(
                                        modifier = Modifier.weight(1f).heightIn(min = 108.dp),
                                        shape = RoundedCornerShape(19.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                                    ) {
                                        TextButton(
                                            onClick = { openTerminal() },
                                            modifier = Modifier.fillMaxSize().padding(10.dp),
                                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalArrangement = Arrangement.spacedBy(7.dp),
                                                horizontalAlignment = Alignment.Start
                                            ) {
                                                Text("🖥️", fontSize = 25.sp)
                                                Text("Terminal Linux", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                Text("Abrir o ambiente Linux", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                    Card(
                                        modifier = Modifier.weight(1f).heightIn(min = 108.dp),
                                        shape = RoundedCornerShape(19.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                                    ) {
                                        TextButton(
                                            onClick = {
                                                context.startActivity(Intent(context, InstallationLogActivity::class.java))
                                            },
                                            modifier = Modifier.fillMaxSize().padding(10.dp),
                                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalArrangement = Arrangement.spacedBy(7.dp),
                                                horizontalAlignment = Alignment.Start
                                            ) {
                                                Text("⚙️", fontSize = 25.sp)
                                                Text("Instalação", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                Text("Acompanhar etapas", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Card(
                                        modifier = Modifier.weight(1f).heightIn(min = 108.dp),
                                        shape = RoundedCornerShape(19.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                                    ) {
                                        TextButton(
                                            onClick = {
                                                personalizePageOpen = true
                                                libraryPageOpen = false
                                                settingsPageOpen = false
                                            },
                                            modifier = Modifier.fillMaxSize().padding(10.dp),
                                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalArrangement = Arrangement.spacedBy(7.dp),
                                                horizontalAlignment = Alignment.Start
                                            ) {
                                                Text("🎨", fontSize = 25.sp)
                                                Text("Personalizar", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                Text("Tema e cores do app", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                    Card(
                                        modifier = Modifier.weight(1f).heightIn(min = 108.dp),
                                        shape = RoundedCornerShape(19.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                                    ) {
                                        TextButton(
                                            onClick = {
                                                researchMode = if (researchMode == "web") "normal" else "web"
                                                notice = if (researchMode == "web") "Pesquisa na Web ativada. A resposta continuará sendo gerada pelo modelo selecionado."
                                                    else "Pesquisa na Web desativada."
                                            },
                                            modifier = Modifier.fillMaxSize().padding(10.dp),
                                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalArrangement = Arrangement.spacedBy(7.dp),
                                                horizontalAlignment = Alignment.Start
                                            ) {
                                                Text("🌐", fontSize = 25.sp)
                                                Text("Pesquisar na Web", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                Text("Usar pesquisa com IA", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                items(activeConversation.messages.withIndex().toList()) { indexed ->
                    val messageIndex = indexed.index
                    val message = indexed.value
                    val isUser = message.role == "user"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
                        verticalAlignment = Alignment.Top
                    ) {
                        if (!isUser) {
                            NativeBrandLogo(size = 28.dp)
                            Spacer(modifier = Modifier.size(8.dp))
                        }
                        Card(
                            modifier = if (isUser) Modifier.fillMaxWidth(0.92f) else Modifier.weight(1f),
                            shape = RoundedCornerShape(if (isUser) 22.dp else 8.dp),
                            colors = CardDefaults.cardColors(containerColor = if (isUser) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        ) {
                            Column(modifier = Modifier.padding(if (isUser) 12.dp else 4.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text(if (isUser) "Você" else "Gemini", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                if (message.text.isNotBlank()) Text(message.text)
                                if (message.localAttachments.isNotEmpty()) {
                                    message.localAttachments.forEach { attachment ->
                                        if (attachment.mimeType.startsWith("image/")) {
                                            NativeAttachmentImage(
                                                uri = attachment.uri,
                                                modifier = Modifier.fillMaxWidth(),
                                                maxHeight = 280.dp
                                            )
                                            Text(attachment.displayName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        } else {
                                            Text("📎 ${attachment.displayName}", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                } else {
                                    message.attachmentNames.forEach { Text("📎 $it", style = MaterialTheme.typography.bodySmall) }
                                }
                                if (message.text.isBlank() && message.attachmentNames.isEmpty()) Text("Mensagem vazia")
                                if (!isUser && message.text.isNotBlank()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(onClick = { copyMessageText(message.text) }) { Text("⧉", fontSize = 16.sp) }
                                        TextButton(onClick = { updateMessageReaction(messageIndex, "like") }) { Text(if (message.reaction == "like") "👍✓" else "👍", color = if (message.reaction == "like") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) }
                                        TextButton(onClick = { updateMessageReaction(messageIndex, "dislike") }) { Text(if (message.reaction == "dislike") "👎✓" else "👎", color = if (message.reaction == "dislike") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant) }
                                    }
                                }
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
                shape = RoundedCornerShape(27.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                shadowElevation = 7.dp
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (voiceListening) {
                        Row(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f), RoundedCornerShape(13.dp)).padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("▂ ▅ ▃ ▆", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge)
                                Text(voiceStatus, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                            }
                            TextButton(onClick = { stopSpeechRecognition() }) { Text("Parar") }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { webSearchEnabled = !webSearchEnabled }, enabled = !sending) {
                            Text(if (webSearchEnabled) "🌐 Web ✓" else "🌐 Web", color = if (webSearchEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { deepResearchEnabled = !deepResearchEnabled }, enabled = !sending) {
                            Text(if (deepResearchEnabled) "🧠 Deep ✓" else "🧠 Deep", color = if (deepResearchEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (pendingFiles.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            pendingFiles.forEach { file ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (file.mimeType.startsWith("image/")) {
                                        NativeAttachmentImage(
                                            uri = file.uri.toString(),
                                            modifier = Modifier.fillMaxWidth(),
                                            maxHeight = 150.dp
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            if (file.mimeType.startsWith("image/")) "🖼️ ${file.displayName}" else "📎 ${file.displayName}",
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
                    }

                    if (researchMode == "browser") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("🌐 Navegador WebView ativado", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            TextButton(onClick = { researchMode = "normal" }) { Text("×") }
                        }
                    }
                    if (webSearchEnabled) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("🌐 Pesquisa na Web ativada", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            TextButton(onClick = { webSearchEnabled = false }) { Text("×") }
                        }
                    }
                    if (deepResearchEnabled) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("🧠 Deep Research ativado", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            TextButton(onClick = { deepResearchEnabled = false }) { Text("×") }
                        }
                    }
                    if (thinkingMode) {
                        Text(
                            "◉ Pensar mais ativado",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Box(modifier = Modifier.fillMaxWidth().heightIn(min = 34.dp, max = 76.dp)) {
                        if (composer.isEmpty()) {
                            Text(
                                "Pergunte ao Gemini...",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        BasicTextField(
                            value = composer,
                            onValueChange = { composer = it },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 34.dp, max = 76.dp),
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
                                Text("＋", fontSize = (28f * buttonScale).sp, fontWeight = FontWeight.Light)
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
                                    text = { Text("🖼️  Fotos") },
                                    onClick = {
                                        attachmentMenuOpen = false
                                        photosPicker.launch(arrayOf("image/*"))
                                    },
                                    enabled = !sending
                                )
                                DropdownMenuItem(
                                    text = { Text("📦  Arquivos e instaladores") },
                                    onClick = {
                                        attachmentMenuOpen = false
                                        filePicker.launch(arrayOf("*/*"))
                                    },
                                    enabled = !sending
                                )
                                DropdownMenuItem(
                                    text = { Text("🌐  Pesquisar com WebView") },
                                    onClick = {
                                        researchMode = "browser"
                                        attachmentMenuOpen = false
                                        notice = "O navegador será aberto ao enviar sua pergunta; a resposta continuará usando $selectedModel."
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("🧠  Deep Research") },
                                    onClick = {
                                        deepResearchEnabled = !deepResearchEnabled
                                        attachmentMenuOpen = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("🕶️  Chat temporário") },
                                    onClick = {
                                        attachmentMenuOpen = false
                                        createNewChat(temporary = true)
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(if (thinkingMode) "🧠  Pensar mais (ativado)" else "🧠  Pensar mais")
                                    },
                                    onClick = {
                                        thinkingMode = !thinkingMode
                                        attachmentMenuOpen = false
                                    },
                                    enabled = selectedModel.startsWith("gemini-2.5") ||
                                        selectedModel.startsWith("gemini-3") ||
                                        selectedModel == "gemini-4-hydrogen" ||
                                        selectedModel == "gemini-helium"
                                )
                            }
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        TextButton(
                            onClick = {
                                if (voiceListening) {
                                    stopSpeechRecognition()
                                } else {
                                    val permission = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
                                    if (permission == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                        startSpeechRecognition()
                                    } else {
                                        microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            enabled = !sending
                        ) {
                            Text(if (voiceListening) "■" else "🎙️", fontSize = (20f * buttonScale).sp, color = if (voiceListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                        }

                        Button(
                            onClick = { sendMessage() },
                            modifier = Modifier.size((40f * buttonScale).dp),
                            shape = CircleShape,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                            enabled = !sending && (composer.isNotBlank() || pendingFiles.isNotEmpty())
                        ) {
                            Text(if (sending) "…" else "↑", fontSize = (22f * buttonScale).sp)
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
    }

    if (clearHistoryConfirm) {
        AlertDialog(
            onDismissRequest = { clearHistoryConfirm = false },
            title = { Text("Limpar histórico local?") },
            text = { Text("Todas as conversas salvas serão removidas deste dispositivo. Esta ação não pode ser desfeita.") },
            confirmButton = {
                TextButton(onClick = {
                    val fresh = ChatConversation()
                    saveConversations(listOf(fresh))
                    activeConversationId = fresh.id
                    temporaryChat = false
                    temporaryConversation = null
                    clearHistoryConfirm = false
                    notice = "Histórico local limpo."
                }) { Text("Limpar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { clearHistoryConfirm = false }) { Text("Cancelar") } }
        )
    }

    val renameTarget = conversations.firstOrNull { it.id == renameTargetId }
    if (renameTargetId != null && renameTarget != null) {
        AlertDialog(
            onDismissRequest = { renameTargetId = null },
            title = { Text("✏️ Renomear conversa") },
            text = {
                OutlinedTextField(
                    value = renameChatTitle,
                    onValueChange = { renameChatTitle = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Nome da conversa") }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val newTitle = renameChatTitle.trim()
                        if (newTitle.isNotBlank()) {
                            updateSavedConversation(renameTarget.id) { it.copy(title = newTitle) }
                        }
                        renameTargetId = null
                    },
                    enabled = renameChatTitle.isNotBlank()
                ) { Text("Salvar") }
            },
            dismissButton = {
                TextButton(onClick = { renameTargetId = null }) { Text("Cancelar") }
            }
        )
    }

    val deleteTarget = conversations.firstOrNull { it.id == deleteTargetId }
    if (deleteTargetId != null && deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTargetId = null },
            title = { Text("🗑️ Apagar conversa?") },
            text = { Text("A conversa \"${deleteTarget.title}\" será removida permanentemente deste dispositivo.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteSavedConversation(deleteTarget.id)
                        deleteTargetId = null
                    }
                ) { Text("Apagar") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTargetId = null }) { Text("Cancelar") }
            }
        )
    }

}


@Composable
private fun ChatActionsMenu(
    conversation: ChatConversation,
    onPin: () -> Unit,
    onHide: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember(conversation.id) { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }) { Text("⋮", fontSize = 22.sp) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(if (conversation.pinned) "📌 Desafixar" else "📌 Fixar") },
                onClick = { expanded = false; onPin() }
            )
            DropdownMenuItem(
                text = { Text(if (conversation.hidden) "👁️ Mostrar" else "🙈 Ocultar") },
                onClick = { expanded = false; onHide() }
            )
            DropdownMenuItem(
                text = { Text("✏️ Renomear") },
                onClick = { expanded = false; onRename() }
            )
            DropdownMenuItem(
                text = { Text("🔗 Compartilhar") },
                onClick = { expanded = false; onShare() }
            )
            DropdownMenuItem(
                text = { Text("🗑️ Apagar") },
                onClick = { expanded = false; onDelete() }
            )
        }
    }
}

internal suspend fun prepareEnvironment(context: Context, app: GeminiMobileApp) {
    if (app.environmentPrepared || app.setupIsRunning) return
    if (!app.bootstrapSucceeded) {
        app.failSetup("O ambiente de inicialização PRoot não foi preparado.")
        return
    }
    app.beginSetup("ambiente de programação")
    app.appendTerminalLog("> Preparação única: Debian, Node.js, Git, GitHub CLI, Gemini CLI e Gemini API CLI\\n")
    try {
        if (!isDebianInstalled(app)) {
            app.setSetupStage("debian", "Baixando e instalando Debian ARM64", startPercent = 5)
            val code = runPrCli(
                app,
                listOf("install", "debian"),
                direct = false,
                onOutput = { chunk -> app.appendTerminalLog(chunk) }
            )
            if (code != 0) throw IllegalStateException("A instalação do Debian terminou com código $code.")
        }
        app.installAndroidBrowserBridge()
        app.syncCliApiKeyToDebian()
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
            app.appendTerminalLog("Todas as ferramentas já estavam instaladas.\\n")
        } else {
            app.setSetupStage("base", "Instalando o ambiente completo", startPercent = 22)
            val script = context.assets.open("install-gemini-tools.sh").bufferedReader().use { it.readText() }
            val installCode = runPrCli(
                app,
                loginPrefix + script,
                direct = true,
                onOutput = { chunk -> handleInstallOutput(app, chunk) }
            )
            if (installCode != 0) throw IllegalStateException("A preparação terminou com código $installCode.")
            app.completeSetup()
        }
    } catch (error: Exception) {
        app.failSetup(error.message ?: error.javaClass.simpleName)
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
    if (size <= 0L) {
        size = runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        }.getOrDefault(-1L)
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
