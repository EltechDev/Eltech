package com.rozetka.presentation.ui.moodle

import com.rozetka.domain.repository.MoodleRepository
import com.rozetka.domain.repository.UserRepository
import com.rozetka.model.*
import com.rozetka.presentation.ui.moodle.quiz.ActiveQuizUiState
import com.rozetka.presentation.ui.moodle.quiz.ActiveQuizViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import java.lang.reflect.Proxy
import java.net.SocketTimeoutException

@OptIn(ExperimentalCoroutinesApi::class)
class ActiveQuizViewModelTest {
    @After fun resetDispatcher() { Dispatchers.resetMain() }
    private inline fun <reified T> unused(): T = Proxy.newProxyInstance(
        T::class.java.classLoader, arrayOf(T::class.java)
    ) { _, method, _ -> error("Unexpected call: " + method.name) } as T
    private val user = object : UserRepository by unused<UserRepository>() {
        override suspend fun getMoodleSession() = "rest:test"
    }
    private val attempt = ActiveQuizAttempt("12", "", "", listOf(
        QuizQuestion("1", "1", "", "", QuestionType.UNKNOWN, emptyList(), "<input>")
    ), mapOf("slots" to "1"))

    @Test fun `form snapshots replace cleared checkbox answers and reject a stale renderer`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repository = object : MoodleRepository by unused<MoodleRepository>() {
            override suspend fun getActiveAttempt(moodleSession: String, attemptUrl: String) = attempt
        }
        val vm = ActiveQuizViewModel(repository, user)
        vm.loadAttempt("api-attempt:12")
        advanceUntilIdle()
        vm.updateRenderedAnswers("12", mapOf("q1_choice" to "1", "q1_:sequencecheck" to "2"), 1)
        assertEquals(1, (vm.uiState.value as ActiveQuizUiState.Active).answeredQuestions)
        vm.updateRenderedAnswers("12", mapOf("q1_:sequencecheck" to "2"), 0)
        vm.updateRenderedAnswers("old-attempt", mapOf("wrong" to "1"), 1)
        val state = vm.uiState.value as ActiveQuizUiState.Active
        assertFalse(state.selectedAnswers.containsKey("q1_choice"))
        assertEquals("2", state.selectedAnswers["q1_:sequencecheck"])
        assertEquals(0, state.answeredQuestions)
        assertTrue(state.formReady)
    }

    @Test fun `submission timeout preserves answers and allows retry with the same API fields`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        var fail = true
        val repository = object : MoodleRepository by unused<MoodleRepository>() {
            override suspend fun getActiveAttempt(moodleSession: String, attemptUrl: String) = attempt
            override suspend fun submitQuizAnswers(moodleSession: String, attemptId: String, answers: Map<String, String>,
                hiddenInputs: Map<String, String>, isFinish: Boolean): Boolean {
                assertEquals("12", attemptId)
                assertEquals("0", answers["q1_answer"])
                assertEquals("1", hiddenInputs["slots"])
                assertTrue(isFinish)
                if (fail) throw SocketTimeoutException("timeout")
                return true
            }
        }
        val vm = ActiveQuizViewModel(repository, user)
        vm.loadAttempt("api-attempt:12")
        advanceUntilIdle()
        vm.updateRenderedAnswers("12", mapOf("q1_answer" to "0"), 1)
        vm.submitTest()
        advanceUntilIdle()
        val state = vm.uiState.value as ActiveQuizUiState.Active
        assertNotNull(state.error)
        assertFalse(state.submitting)
        assertEquals("0", state.selectedAnswers["q1_answer"])
        assertEquals(1, state.answeredQuestions)
        fail = false
        vm.submitTest()
        advanceUntilIdle()
        assertEquals(ActiveQuizUiState.Finished, vm.uiState.value)
    }
}
