package com.rozetka.presentation.ui.moodle.quiz



import com.rozetka.presentation.ui.moodle.toMoodleMessage
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rozetka.domain.repository.MoodleRepository
import com.rozetka.domain.repository.UserRepository
import com.rozetka.model.ActiveQuizAttempt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface ActiveQuizUiState {
    object Loading : ActiveQuizUiState
    data class Active(
        val attempt: ActiveQuizAttempt,
        val selectedAnswers: Map<String, String>,
        val answeredQuestions: Int = 0,
        val formReady: Boolean = false,
        val submitting: Boolean = false,
        val error: String? = null
    ) : ActiveQuizUiState
    object Finished : ActiveQuizUiState
    data class Error(val message: String) : ActiveQuizUiState
}

class ActiveQuizViewModel(
    private val repository: MoodleRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<ActiveQuizUiState>(ActiveQuizUiState.Loading)
    val uiState: StateFlow<ActiveQuizUiState> = _uiState.asStateFlow()

    fun loadAttempt(attemptUrl: String) {
        if (_uiState.value is ActiveQuizUiState.Active) return
        viewModelScope.launch(kotlinx.coroutines.CoroutineExceptionHandler { _, error ->
            _uiState.value = ActiveQuizUiState.Error(error.toMoodleMessage())
        }) {
            _uiState.value = ActiveQuizUiState.Loading
            val session = userRepository.getMoodleSession() ?: ""
            val attempt = repository.getActiveAttempt(session, attemptUrl)
            if (attempt != null) {
                _uiState.value = ActiveQuizUiState.Active(attempt, emptyMap())
            } else {
                // Если не удалось загрузить, возможно сессия истекла
                if (session.isEmpty()) {
                    _uiState.value = ActiveQuizUiState.Error("Сессия не найдена. Пожалуйста, авторизуйтесь в Moodle.")
                } else {
                    _uiState.value = ActiveQuizUiState.Error("Не удалось загрузить тест. Возможно, сессия истекла или тип вопросов не поддерживается.")
                }
            }
        }
    }

    fun renderFailed() {
        val current = _uiState.value as? ActiveQuizUiState.Active ?: return
        _uiState.value = current.copy(error = "Не удалось прочитать ответы. Попытка не завершена.")
    }

    fun updateRenderedAnswers(attemptId: String, answers: Map<String, String>, answeredQuestions: Int) {
        val current = _uiState.value as? ActiveQuizUiState.Active ?: return
        if (current.attempt.attemptId != attemptId || current.submitting) return
        _uiState.value = current.copy(selectedAnswers = answers,
            answeredQuestions = answeredQuestions.coerceIn(0, current.attempt.questions.size), formReady = true)
    }

    fun submitRenderedAnswers(answers: Map<String, String>) {
        val current = _uiState.value as? ActiveQuizUiState.Active ?: return
        _uiState.value = current.copy(selectedAnswers = answers)
        submitTest()
    }

    fun submitTest() {
        val currentState = _uiState.value
        if (currentState is ActiveQuizUiState.Active && !currentState.submitting) {
            _uiState.value = currentState.copy(submitting = true, error = null)
            viewModelScope.launch(kotlinx.coroutines.CoroutineExceptionHandler { _, error ->
            _uiState.value = currentState.copy(error = error.toMoodleMessage())
        }) {
                val session = userRepository.getMoodleSession() ?: ""
                val success = repository.submitQuizAnswers(
                    moodleSession = session,
                    attemptId = currentState.attempt.attemptId,
                    answers = currentState.selectedAnswers,
                    hiddenInputs = currentState.attempt.hiddenInputs,
                    isFinish = true // Завершаем попытку
                )

                if (success) {
                    _uiState.value = ActiveQuizUiState.Finished
                } else {
                    _uiState.value = currentState.copy(error = "Ошибка при отправке ответов. Попробуйте снова.")
                }
            }
        }
    }
}
