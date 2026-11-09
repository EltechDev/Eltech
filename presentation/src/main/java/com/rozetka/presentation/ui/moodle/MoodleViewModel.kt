package com.rozetka.presentation.ui.moodle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rozetka.domain.repository.MoodleRepository
import com.rozetka.domain.repository.UserRepository
import com.rozetka.model.CourseSection
import com.rozetka.model.GradeItem
import com.rozetka.model.MoodleAssignment
import com.rozetka.model.MoodleCourse
import com.rozetka.model.MoodleForum
import com.rozetka.model.ParticipantItem
import com.rozetka.network.ext.toUserMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.update

sealed interface MoodleUiState {
    object Initial : MoodleUiState
    object Loading : MoodleUiState
    data class Success(val courses: List<MoodleCourse>) : MoodleUiState
    data class Error(val message: String) : MoodleUiState
    object Authenticating : MoodleUiState
    data class DetailSuccess(
        val sections: List<CourseSection>,
        val grades: List<GradeItem>,
        val participants: List<ParticipantItem>,
        val participantsPage: Int = 0,
        val hasMoreParticipants: Boolean = false,
        val isLoadingMore: Boolean = false,
        val assignments: List<MoodleAssignment> = emptyList(),
        val forums: List<MoodleForum> = emptyList(),
        val courseId: String = "",
        val loadingTabs: Set<Int> = emptySet(),
        val loadedTabs: Set<Int> = emptySet(),
        val tabErrors: Map<Int, String> = emptyMap(),
        val participantsError: String? = null
    ) : MoodleUiState
}

class MoodleViewModel(
    private val repository: MoodleRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<MoodleUiState>(MoodleUiState.Initial)
    val uiState: StateFlow<MoodleUiState> = _uiState.asStateFlow()

    private val _detailState = MutableStateFlow(
        MoodleUiState.DetailSuccess(emptyList(), emptyList(), emptyList())
    )
    val detailState = _detailState.asStateFlow()

    fun checkExistingSession() {
        viewModelScope.launch {
            val session = userRepository.getMoodleSession()
            if (!session.isNullOrEmpty() && session.startsWith("rest:")) {
                loadCourses(session)
            } else {
                _uiState.value = MoodleUiState.Initial
            }
        }
    }

    private suspend fun loadCourses(session: String) {
        _uiState.value = MoodleUiState.Loading
        try {
            val courses = repository.getCourses(session)
            _uiState.value = MoodleUiState.Success(courses)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _uiState.value = MoodleUiState.Error(e.toMoodleMessage())
        }
    }

    val authBusy = MutableStateFlow(false)
    val authError = MutableStateFlow<String?>(null)

    fun authenticate(username: String, password: String, token: String) {
        if (authBusy.value) return
        viewModelScope.launch {
            authBusy.value = true
            authError.value = null
            try {
                val credential = if (token.isNotBlank()) repository.connectToken(token)
                    else repository.login(username, password)
                userRepository.saveMoodleSession(credential)
                loadCourses(credential)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                authError.value = e.toMoodleMessage()
            } finally { authBusy.value = false }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val session = userRepository.getMoodleSession()
            if (session.isNullOrBlank() || !session.startsWith("rest:")) startAuth() else loadCourses(session)
        }
    }

    fun startAuth() {
        _uiState.value = MoodleUiState.Authenticating
    }

    fun loadCourseDetail(courseId: String) {
        if (_detailState.value.courseId == courseId) return
        _detailState.value = MoodleUiState.DetailSuccess(emptyList(), emptyList(), emptyList(), courseId = courseId)
        loadCourseTab(courseId, 0)
    }

    fun loadCourseTab(courseId: String, tab: Int, retry: Boolean = false) {
        require(tab in 0..4)
        val current = _detailState.value
        if (current.courseId != courseId || tab in current.loadingTabs ||
            (!retry && (tab in current.loadedTabs || tab in current.tabErrors))) return
        _detailState.value = current.copy(loadingTabs = current.loadingTabs + tab, tabErrors = current.tabErrors - tab)
        viewModelScope.launch {
            try {
                val session = userRepository.getMoodleSession().orEmpty()
                val applyResult: (MoodleUiState.DetailSuccess) -> MoodleUiState.DetailSuccess = when (tab) {
                    0 -> repository.getCourseDetail(session, courseId).let { data -> { state -> state.copy(sections = data) } }
                    1 -> repository.getAssignments(session, courseId).let { data -> { state -> state.copy(assignments = data) } }
                    2 -> repository.getCourseGrades(session, courseId).let { data -> { state -> state.copy(grades = data) } }
                    3 -> repository.getForums(session, courseId).let { data -> { state -> state.copy(forums = data) } }
                    else -> repository.getCourseParticipants(session, courseId, 0).let { (data, more) ->
                        { state -> state.copy(participants = data, participantsPage = 0, hasMoreParticipants = more) }
                    }
                }
                _detailState.update { state ->
                    if (state.courseId != courseId) state else applyResult(state).copy(
                        loadingTabs = state.loadingTabs - tab, loadedTabs = state.loadedTabs + tab,
                        tabErrors = state.tabErrors - tab)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _detailState.update { state ->
                    if (state.courseId != courseId) state else state.copy(
                        loadingTabs = state.loadingTabs - tab, tabErrors = state.tabErrors + (tab to e.toMoodleMessage()))
                }
            }
        }
    }

    fun loadNextParticipantsPage(courseId: String) {
        val current = _detailState.value
        if (current.courseId != courseId || !current.hasMoreParticipants || current.isLoadingMore) return
        _detailState.value = current.copy(isLoadingMore = true, participantsError = null)
        viewModelScope.launch {
            try {
                val session = userRepository.getMoodleSession().orEmpty()
                val next = current.participantsPage + 1
                val (users, more) = repository.getCourseParticipants(session, courseId, next)
                _detailState.update { state ->
                    if (state.courseId != courseId) state else state.copy(
                        participants = (state.participants + users).distinctBy { it.id },
                        participantsPage = next, hasMoreParticipants = more, isLoadingMore = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _detailState.update { state ->
                    if (state.courseId != courseId) state else state.copy(isLoadingMore = false, participantsError = e.toMoodleMessage())
                }
            }
        }
    }
}
