package com.rozetka.presentation.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rozetka.domain.repository.UsersRepository
import com.rozetka.model.User
import com.rozetka.domain.util.StringObject.ApiToken
import com.rozetka.network.ext.toUserMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val usersRepository: UsersRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<ProfileUiState>(ProfileUiState.Loading)
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()
    private val _groupChatLink = MutableStateFlow<String?>(null)
    val groupChatLink = _groupChatLink.asStateFlow()


    init {
        getProfile()
    }

    fun getProfile() {
        val token = ApiToken
        _groupChatLink.value = null
        viewModelScope.launch {
            try {
                val link = com.rozetka.network.MospolytechMethods().getGroupChat(token)
                if (token == ApiToken) _groupChatLink.value = link
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // A missing group invitation does not prevent loading services.
            }
        }
        viewModelScope.launch {
            _uiState.value = ProfileUiState.Loading

            usersRepository.getUserProfile(ApiToken)
                .collect { result ->
                    result.fold(
                        onSuccess = { payData ->
                            _uiState.value = ProfileUiState.Success(payData)
                        },
                        onFailure = { throwable ->
                            _uiState.value = ProfileUiState.Error(throwable.toUserMessage())
                        }
                    )
                }
        }
    }
}


sealed interface ProfileUiState {
    data class Success(val data: User) : ProfileUiState
    data class Error(val message: String) : ProfileUiState
    object Loading : ProfileUiState
}
