package com.rozetka.data

import android.content.Context
import com.rozetka.model.MessageModelItem
import com.rozetka.model.MessageDialogItem
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest

/** Account-scoped encrypted snapshots. Disk and encryption work stays off the UI thread. */
class ChatCache(private val context: Context) {
    private val storage by lazy { SecureStorage(context.applicationContext) }

    suspend fun readChats(token: String): List<MessageModelItem>? = withContext(Dispatchers.IO) {
        read(token, "list")?.let { runCatching { Json.decodeFromString<List<MessageModelItem>>(it) }.getOrNull() }
    }

    suspend fun writeChats(token: String, messages: List<MessageModelItem>) = withContext(Dispatchers.IO) {
        write(token, "list", Json.encodeToString(messages))
    }

    suspend fun readDialog(token: String, userId: String): List<MessageDialogItem>? = withContext(Dispatchers.IO) {
        read(token, userId)?.let { runCatching { Json.decodeFromString<List<MessageDialogItem>>(it) }.getOrNull() }
    }

    suspend fun writeDialog(token: String, userId: String, messages: List<MessageDialogItem>) = withContext(Dispatchers.IO) {
        write(token, userId, Json.encodeToString(messages))
    }

    private fun key(token: String, conversation: String): String =
        MessageDigest.getInstance("SHA-256").digest("$token:$conversation".toByteArray())
            .joinToString("") { "%02x".format(it) }

    private suspend fun read(token: String, conversation: String): String? = withContext(Dispatchers.IO) {
        if (token.isBlank()) null else runCatching { storage.readChatCache(key(token, conversation)) }.getOrNull()
    }

    private suspend fun write(token: String, conversation: String, json: String) = withContext(Dispatchers.IO) {
        if (token.isNotBlank()) runCatching { storage.writeChatCache(key(token, conversation), json) }
        Unit
    }
}
