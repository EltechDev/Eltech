package com.rozetka.presentation.ui.academicPerformance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rozetka.data.SecureStorage
import com.rozetka.model.AcademicPerformanceItem
import com.rozetka.network.MospolytechMethods
import com.rozetka.domain.util.StringObject
import com.rozetka.network.ext.toUserMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface AcademicPerformanceUiState {
    data class Success(val data: List<AcademicPerformanceItem>) : AcademicPerformanceUiState
    data class Error(val message: String? = null) : AcademicPerformanceUiState
    object Loading : AcademicPerformanceUiState
}

class AcademicPerformanceViewModel(
    private val repository: MospolytechMethods,
    private val secureStorage: SecureStorage? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow<AcademicPerformanceUiState>(AcademicPerformanceUiState.Loading)
    val uiState: StateFlow<AcademicPerformanceUiState> = _uiState.asStateFlow()

    private var cachedAllSemesters: List<AcademicPerformanceItem>? = null
    private var loadedForToken: String = ""

    fun loadAcademicPerformance(forceRefresh: Boolean = false) {
        val token = StringObject.ApiToken.ifEmpty { secureStorage?.getToken().orEmpty() }
        if (token.isBlank()) {
            _uiState.value = AcademicPerformanceUiState.Error("Нет авторизации")
            return
        }

        val cache = cachedAllSemesters
        if (!forceRefresh && cache != null && loadedForToken == token) {
            _uiState.value = AcademicPerformanceUiState.Success(cache)
            return
        }

        viewModelScope.launch {
            _uiState.value = AcademicPerformanceUiState.Loading
            try {
                val result = repository.getAcademicPerformanceBySemestr(token, "-1")
                cachedAllSemesters = result.academicPerformance
                loadedForToken = token
                _uiState.value = AcademicPerformanceUiState.Success(result.academicPerformance)
            } catch (e: Exception) {
                if (_uiState.value !is AcademicPerformanceUiState.Success) {
                    _uiState.value = AcademicPerformanceUiState.Error(e.toUserMessage())
                }
            }
        }
    }
}
