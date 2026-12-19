package com.geminiclimobile

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

data class GeminiReply(
    val text: String,
    val uploadedFiles: List<GeminiFileRef>
)

object GeminiApiClient {
    private const val API_BASE = "https://generativelanguage.googleapis.com/v1beta"
    private const val UPLOAD_BASE = "https://generativelanguage.googleapis.com/upload/v1beta/files"
    private const val CONNECT_TIMEOUT_MS = 30_000
    private const val READ_TIMEOUT_MS = 180_000
    private const val FILE_EXPIRATION_MS = 48L * 60L * 60L * 1000L

    fun listModels(apiKey: String): List<String> {
        val connection = openConnection("$API_BASE/models", "GET", apiKey)
        try {
            val body = readResponse(connection)
            val array = JSONObject(body).optJSONArray("models") ?: JSONArray()
            return buildList {
                for (i in 0 until array.length()) {
                    val model = array.getJSONObject(i)
                    val methods = model.optJSONArray("supportedGenerationMethods") ?: JSONArray()
                    val supportsGenerate = (0 until methods.length()).any {
                        methods.optString(it) == "generateContent"
                    }
                    val name = model.optString("name").removePrefix("models/")
                    if (supportsGenerate && name.startsWith("gemini-")) add(name)
                }
            }.distinct().sortedWith(compareBy<String>({ !it.contains("flash") }, { it }))
        } finally {
            connection.disconnect()
        }
    }

    fun generate(
        context: Context,
        apiKey: String,
        model: String,
        history: List<ChatMessage>,
        prompt: String,
        attachments: List<PendingChatFile>,
        thinkingMode: Boolean = false,
        onProgress: (String) -> Unit
    ): GeminiReply {
        val uploaded = attachments.mapIndexed { index, attachment ->
            onProgress("Enviando arquivo ${index + 1} de ${attachments.size}: ${attachment.displayName}")
            uploadFile(context, apiKey, attachment)
        }

        val contents = JSONArray()
        history.forEach { message -> contents.put(messageToJson(message)) }

        val currentParts = JSONArray()
        if (prompt.isNotBlank()) currentParts.put(JSONObject().put("text", prompt))
        uploaded.forEach { file ->
            currentParts.put(
                JSONObject().put(
                    "fileData",
                    JSONObject()
                        .put("mimeType", file.mimeType)
                        .put("fileUri", file.uri)
                )
            )
        }
        if (currentParts.length() == 0) {
            currentParts.put(JSONObject().put("text", "Analise os arquivos anexados."))
        }
        contents.put(
            JSONObject()
                .put("role", "user")
                .put("parts", currentParts)
        )

        onProgress("Enviando mensagem para o modelo $model")
        val request = JSONObject().put("contents", contents)
        if (thinkingMode) {
            val thinkingConfig = when {
                model.startsWith("gemini-2.5") ->
                    JSONObject().put("thinkingBudget", -1)
                model.startsWith("gemini-3") ->
                    JSONObject().put("thinkingLevel", "HIGH")
                else -> null
            }
            if (thinkingConfig != null) {
                request.put(
                    "generationConfig",
                    JSONObject().put("thinkingConfig", thinkingConfig)
                )
            }
        }
        val requestBody = request.toString()
        val connection = openConnection("$API_BASE/models/$model:generateContent", "POST", apiKey)
        try {
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.doOutput = true
            connection.outputStream.use { output ->
                BufferedOutputStream(output).use { it.write(requestBody.toByteArray(Charsets.UTF_8)) }
            }
            val response = JSONObject(readResponse(connection))
            val candidates = response.optJSONArray("candidates")
            if (candidates == null || candidates.length() == 0) {
                throw IllegalStateException("O Gemini não retornou uma resposta. Verifique o modelo, a chave e os limites da API.")
            }
            val parts = candidates.getJSONObject(0)
                .optJSONObject("content")
                ?.optJSONArray("parts") ?: JSONArray()
            val answer = buildString {
                for (i in 0 until parts.length()) {
                    val text = parts.optJSONObject(i)?.optString("text").orEmpty()
                    if (text.isNotBlank()) {
                        if (isNotEmpty()) append("\n")
                        append(text)
                    }
                }
            }.trim()
            if (answer.isBlank()) {
                throw IllegalStateException("O modelo terminou sem retornar texto. Tente outra mensagem ou outro modelo.")
            }
            onProgress("Resposta recebida")
            return GeminiReply(answer, uploaded)
        } finally {
            connection.disconnect()
        }
    }

    private fun messageToJson(message: ChatMessage): JSONObject {
        val parts = JSONArray()
        if (message.text.isNotBlank()) parts.put(JSONObject().put("text", message.text))
        message.files.forEach { file ->
            // Files API files expire after 48 hours; old labels remain visible in chat history.
            if (file.uri.isNotBlank() && System.currentTimeMillis() - file.uploadedAt < FILE_EXPIRATION_MS) {
                parts.put(
                    JSONObject().put(
                        "fileData",
                        JSONObject()
                            .put("mimeType", file.mimeType)
                            .put("fileUri", file.uri)
                    )
                )
            }
        }
        if (parts.length() == 0) parts.put(JSONObject().put("text", message.text))
        return JSONObject()
            .put("role", if (message.role == "model") "model" else "user")
            .put("parts", parts)
    }

    private fun uploadFile(context: Context, apiKey: String, file: PendingChatFile): GeminiFileRef {
        require(file.sizeBytes > 0L) { "Não foi possível determinar o tamanho de ${file.displayName}." }
        require(file.sizeBytes <= 2L * 1024L * 1024L * 1024L) {
            "O arquivo ${file.displayName} ultrapassa o limite suportado de 2 GB."
        }
        val mimeType = file.mimeType.ifBlank { "application/octet-stream" }
        val metadata = JSONObject().put(
            "file",
            JSONObject().put("display_name", file.displayName.take(512))
        )
        val start = openConnection(UPLOAD_BASE, "POST", apiKey)
        val uploadUrl: String
        try {
            start.setRequestProperty("X-Goog-Upload-Protocol", "resumable")
            start.setRequestProperty("X-Goog-Upload-Command", "start")
            start.setRequestProperty("X-Goog-Upload-Header-Content-Length", file.sizeBytes.toString())
            start.setRequestProperty("X-Goog-Upload-Header-Content-Type", mimeType)
            start.setRequestProperty("Content-Type", "application/json")
            start.doOutput = true
            start.outputStream.use { it.write(metadata.toString().toByteArray(Charsets.UTF_8)) }
            val code = start.responseCode
            if (code !in 200..299) throw apiError(start)
            uploadUrl = start.getHeaderField("X-Goog-Upload-URL")
                ?: throw IllegalStateException("O servidor Gemini não retornou o endereço de upload.")
        } finally {
            start.disconnect()
        }

        val upload = URL(uploadUrl).openConnection() as HttpURLConnection
        upload.connectTimeout = CONNECT_TIMEOUT_MS
        upload.readTimeout = READ_TIMEOUT_MS
        upload.requestMethod = "POST"
        upload.setRequestProperty("Content-Type", mimeType)
        upload.setRequestProperty("X-Goog-Upload-Offset", "0")
        upload.setRequestProperty("X-Goog-Upload-Command", "upload, finalize")
        upload.setFixedLengthStreamingMode(file.sizeBytes)
        upload.doOutput = true
        try {
            context.contentResolver.openInputStream(file.uri)?.use { input ->
                BufferedInputStream(input).use { source ->
                    BufferedOutputStream(upload.outputStream).use { destination ->
                        val buffer = ByteArray(64 * 1024)
                        var total = 0L
                        while (true) {
                            val read = source.read(buffer)
                            if (read < 0) break
                            total += read
                            if (total > file.sizeBytes) throw IllegalStateException("O arquivo mudou durante o envio.")
                            destination.write(buffer, 0, read)
                        }
                        if (total != file.sizeBytes) {
                            throw IllegalStateException("O arquivo foi lido incompletamente: ${file.displayName}.")
                        }
                    }
                }
            } ?: throw IllegalStateException("Não foi possível abrir ${file.displayName}.")
            val body = JSONObject(readResponse(upload))
            val fileObject = body.optJSONObject("file") ?: body
            val name = fileObject.optString("name")
            val uri = fileObject.optString("uri")
            if (name.isBlank() || uri.isBlank()) {
                throw IllegalStateException("O servidor Gemini não confirmou o arquivo ${file.displayName}.")
            }
            awaitFileReady(apiKey, name)
            return GeminiFileRef(
                name = name,
                uri = uri,
                mimeType = fileObject.optString("mimeType", mimeType),
                displayName = file.displayName
            )
        } finally {
            upload.disconnect()
        }
    }

    private fun awaitFileReady(apiKey: String, fileName: String) {
        repeat(60) {
            val connection = openConnection("$API_BASE/$fileName", "GET", apiKey)
            val file = try {
                JSONObject(readResponse(connection))
            } finally {
                connection.disconnect()
            }
            when (file.optString("state")) {
                "ACTIVE" -> return
                "FAILED" -> throw IllegalStateException("O Gemini não conseguiu processar o arquivo ${file.optString("displayName")}.")
            }
            Thread.sleep(2_000)
        }
        throw IllegalStateException("O processamento do arquivo demorou demais. Tente novamente.")
    }

    private fun openConnection(url: String, method: String, apiKey: String): HttpURLConnection {
        return (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            requestMethod = method
            setRequestProperty("x-goog-api-key", apiKey)
            setRequestProperty("Accept", "application/json")
        }
    }

    private fun readResponse(connection: HttpURLConnection): String {
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        if (code !in 200..299) {
            val detail = runCatching {
                JSONObject(body).optJSONObject("error")?.optString("message")
            }.getOrNull().orEmpty()
            throw IllegalStateException(
                if (detail.isNotBlank()) "Gemini API ($code): $detail" else "Gemini API retornou HTTP $code."
            )
        }
        return body
    }

    private fun apiError(connection: HttpURLConnection): IllegalStateException {
        val code = connection.responseCode
        val body = connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        val detail = runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message")
        }.getOrNull().orEmpty()
        return IllegalStateException(
            if (detail.isNotBlank()) "Gemini Files API ($code): $detail" else "Gemini Files API retornou HTTP $code."
        )
    }
}
