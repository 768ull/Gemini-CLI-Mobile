package com.geminiclimobile

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class GeminiFileRef(
    val name: String,
    val uri: String,
    val mimeType: String,
    val displayName: String,
    val uploadedAt: Long = System.currentTimeMillis()
)

data class ChatLocalAttachment(
    val uri: String,
    val displayName: String,
    val mimeType: String
)

data class ChatMessage(
    val role: String,
    val text: String,
    val files: List<GeminiFileRef> = emptyList(),
    val attachmentNames: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val reaction: String? = null,
    val localAttachments: List<ChatLocalAttachment> = emptyList()
)

data class ChatConversation(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Nova conversa",
    val messages: List<ChatMessage> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis(),
    val pinned: Boolean = false,
    val hidden: Boolean = false
)

data class PendingChatFile(
    val uri: android.net.Uri,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long
)

object ChatHistoryStore {
    private const val PREFS = "gemini_chat_history"
    private const val KEY_CONVERSATIONS = "conversations"

    fun load(context: Context): List<ChatConversation> {
        return runCatching {
            val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_CONVERSATIONS, "[]") ?: "[]"
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) add(parseConversation(array.getJSONObject(i)))
            }.sortedByDescending { it.updatedAt }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, conversations: List<ChatConversation>) {
        val array = JSONArray()
        conversations.forEach { conversation -> array.put(toJson(conversation)) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CONVERSATIONS, array.toString())
            .apply()
    }

    private fun toJson(conversation: ChatConversation) = JSONObject().apply {
        put("id", conversation.id)
        put("title", conversation.title)
        put("updatedAt", conversation.updatedAt)
        put("pinned", conversation.pinned)
        put("hidden", conversation.hidden)
        val messages = JSONArray()
        conversation.messages.forEach { message ->
            messages.put(JSONObject().apply {
                put("role", message.role)
                put("text", message.text)
                put("createdAt", message.createdAt)
                put("reaction", message.reaction ?: JSONObject.NULL)
                put("attachmentNames", JSONArray(message.attachmentNames))
                val files = JSONArray()
                message.files.forEach { file ->
                    files.put(JSONObject().apply {
                        put("name", file.name)
                        put("uri", file.uri)
                        put("mimeType", file.mimeType)
                        put("displayName", file.displayName)
                        put("uploadedAt", file.uploadedAt)
                    })
                }
                put("files", files)
                val localAttachments = JSONArray()
                message.localAttachments.forEach { attachment ->
                    localAttachments.put(JSONObject().apply {
                        put("uri", attachment.uri)
                        put("displayName", attachment.displayName)
                        put("mimeType", attachment.mimeType)
                    })
                }
                put("localAttachments", localAttachments)
            })
        }
        put("messages", messages)
    }

    private fun parseConversation(json: JSONObject): ChatConversation {
        val messagesJson = json.optJSONArray("messages") ?: JSONArray()
        val messages = buildList {
            for (i in 0 until messagesJson.length()) {
                val message = messagesJson.getJSONObject(i)
                val filesJson = message.optJSONArray("files") ?: JSONArray()
                val files = buildList {
                    for (j in 0 until filesJson.length()) {
                        val file = filesJson.getJSONObject(j)
                        add(
                            GeminiFileRef(
                                name = file.optString("name"),
                                uri = file.optString("uri"),
                                mimeType = file.optString("mimeType", "application/octet-stream"),
                                displayName = file.optString("displayName"),
                                uploadedAt = file.optLong("uploadedAt", 0L)
                            )
                        )
                    }
                }
                val attachmentNamesJson = message.optJSONArray("attachmentNames") ?: JSONArray()
                val names = buildList { for (k in 0 until attachmentNamesJson.length()) add(attachmentNamesJson.optString(k)) }
                val localAttachmentsJson = message.optJSONArray("localAttachments") ?: JSONArray()
                val localAttachments = buildList {
                    for (k in 0 until localAttachmentsJson.length()) {
                        val attachment = localAttachmentsJson.optJSONObject(k) ?: continue
                        val uri = attachment.optString("uri")
                        if (uri.isNotBlank()) add(
                            ChatLocalAttachment(
                                uri = uri,
                                displayName = attachment.optString("displayName", "Arquivo"),
                                mimeType = attachment.optString("mimeType", "application/octet-stream")
                            )
                        )
                    }
                }
                add(
                    ChatMessage(
                        role = message.optString("role", "user"),
                        text = message.optString("text"),
                        files = files,
                        attachmentNames = names.ifEmpty { files.map { it.displayName } },
                        createdAt = message.optLong("createdAt", 0L),
                        reaction = message.optString("reaction").takeUnless { it.isBlank() || it == "null" },
                        localAttachments = localAttachments
                    )
                )
            }
        }
        return ChatConversation(
            id = json.optString("id", UUID.randomUUID().toString()),
            title = json.optString("title", "Conversa"),
            messages = messages,
            updatedAt = json.optLong("updatedAt", System.currentTimeMillis()),
            pinned = json.optBoolean("pinned", false),
            hidden = json.optBoolean("hidden", false)
        )
    }
}
