package com.rozetka.presentation.ui.dialog

import android.app.Application
import com.rozetka.data.ChatCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rozetka.domain.util.StringObject
import com.rozetka.model.MessageDialogItem
import com.rozetka.network.MospolytechMethods
import com.rozetka.network.ext.toUserMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

data class PendingMessage(
    val id: String,
    val text: String,
    val files: List<File>,
    val timestamp: String
)

class DialogViewModel(
    private val repository: MospolytechMethods, application: Application
) : ViewModel() {

    private val _uiState = MutableStateFlow<DialogUiState>(DialogUiState.Loading)
    val uiState: StateFlow<DialogUiState> = _uiState.asStateFlow()

    private val _pendingMessages = MutableStateFlow<List<PendingMessage>>(emptyList())
    val pendingMessages: StateFlow<List<PendingMessage>> = _pendingMessages.asStateFlow()

    private val cache = ChatCache(application)
    private val accountToken = StringObject.ApiToken
    private val loadMutex = Mutex()
    private var activeUserId: String? = null
    private var pollingJob: Job? = null

    fun startPolling(userId: String) {
        pollingJob?.cancel()
        if (activeUserId != userId) {
            activeUserId = userId
            _uiState.value = DialogUiState.Loading
        }
        pollingJob = viewModelScope.launch {
            cache.readDialog(accountToken, userId)?.let { saved ->
                _uiState.value = DialogUiState.Success(saved)
            }
            refreshMessages(userId)
            while (isActive) {
                delay(5000)
                refreshMessages(userId)
            }
        }
    }

    fun sendMessage(text: String, userId: String) {
        if (text.isBlank()) return

        val pendingId = UUID.randomUUID().toString()
        val timestamp = LocalDateTime.now().format(DateTimeFormatter.ISO_DATE_TIME)
        _pendingMessages.update { it + PendingMessage(pendingId, text, emptyList(), timestamp) }

        viewModelScope.launch {
            try {
                repository.sendMessageNoFiles(
                    toDialog = userId,
                    token = accountToken,
                    newMessage = text
                )
                refreshMessages(userId)
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _pendingMessages.update { list -> list.filter { it.id != pendingId } }
            }
        }
    }

    fun sendFiles(files: List<File>, userId: String, messageText: String) {
        if (files.isEmpty()) return
        if (files.any { isUnsupportedChatVideo(it.name) }) return

        val pendingId = UUID.randomUUID().toString()
        val timestamp = LocalDateTime.now().format(DateTimeFormatter.ISO_DATE_TIME)
        _pendingMessages.update { it + PendingMessage(pendingId, messageText, files, timestamp) }

        viewModelScope.launch {
            try {
                repository.sendMessageWithFiles(
                    toDialog = userId,
                    token = accountToken,
                    message = messageText,
                    files = files
                )
                refreshMessages(userId)
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _pendingMessages.update { list -> list.filter { it.id != pendingId } }
            }
        }
    }

    fun loadMessages(userId: String, isSilent: Boolean = false) {
        viewModelScope.launch { refreshMessages(userId) }
    }

    private suspend fun refreshMessages(userId: String) = loadMutex.withLock {
        try {
            val messages = repository.getDialogByID(accountToken, userId)
            if (activeUserId == userId) _uiState.value = DialogUiState.Success(messages)
            cache.writeDialog(accountToken, userId, messages)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (activeUserId == userId && _uiState.value !is DialogUiState.Success) {
                _uiState.value = DialogUiState.Error(e.toUserMessage())
            }
        }
    }
    override fun onCleared() {
        super.onCleared()
        pollingJob?.cancel()
    }
}

sealed interface DialogUiState {
    data class Success(val data: List<MessageDialogItem>) : DialogUiState
    data class Error(val message: String) : DialogUiState
    object Loading : DialogUiState
}
