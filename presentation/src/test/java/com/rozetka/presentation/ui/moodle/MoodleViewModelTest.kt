package com.rozetka.presentation.ui.moodle

import com.rozetka.domain.repository.MoodleRepository
import com.rozetka.domain.repository.UserRepository
import com.rozetka.model.CourseSection
import com.rozetka.model.GradeItem
import com.rozetka.model.MoodleCourse
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import java.lang.reflect.Proxy
import java.net.SocketTimeoutException

@OptIn(ExperimentalCoroutinesApi::class)
class MoodleViewModelTest {
    @After fun resetDispatcher() { Dispatchers.resetMain() }

    private inline fun <reified T> unused(): T = Proxy.newProxyInstance(
        T::class.java.classLoader, arrayOf(T::class.java)
    ) { _, method, _ -> error("Unexpected call: " + method.name) } as T

    private val user = object : UserRepository by unused<UserRepository>() {
        override suspend fun getMoodleSession() = "rest:test"
    }

    @Test fun `materials load without requesting grades and grade timeout affects only its tab`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        var gradeCalls = 0
        var failGrades = true
        val section = CourseSection("1", "Week 1", emptyList())
        val repository = object : MoodleRepository by unused<MoodleRepository>() {
            override suspend fun getCourseDetail(moodleSession: String, courseId: String) = listOf(section)
            override suspend fun getCourseGrades(moodleSession: String, courseId: String): List<GradeItem> {
                gradeCalls++
                if (failGrades) throw SocketTimeoutException("timeout")
                return listOf(GradeItem("Task", "", "5", "", ""))
            }
        }
        val vm = MoodleViewModel(repository, user)
        vm.loadCourseDetail("42")
        advanceUntilIdle()
        assertEquals(listOf(section), vm.detailState.value.sections)
        assertEquals(0, gradeCalls)
        vm.loadCourseTab("42", 2)
        advanceUntilIdle()
        assertTrue(vm.detailState.value.tabErrors.containsKey(2))
        assertTrue(vm.detailState.value.loadingTabs.isEmpty())
        assertEquals(listOf(section), vm.detailState.value.sections)
        failGrades = false
        vm.loadCourseTab("42", 2, retry = true)
        advanceUntilIdle()
        assertEquals("5", vm.detailState.value.grades.single().grade)
        assertFalse(vm.detailState.value.tabErrors.containsKey(2))
    }

    @Test fun `late course list cannot overwrite an open course`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val courses = CompletableDeferred<List<MoodleCourse>>()
        val repository = object : MoodleRepository by unused<MoodleRepository>() {
            override suspend fun getCourses(moodleSession: String) = courses.await()
            override suspend fun getCourseDetail(moodleSession: String, courseId: String) =
                listOf(CourseSection(courseId, "Course", emptyList()))
        }
        val vm = MoodleViewModel(repository, user)
        vm.checkExistingSession()
        vm.loadCourseDetail("42")
        runCurrent()
        courses.complete(emptyList())
        advanceUntilIdle()
        assertEquals("42", vm.detailState.value.courseId)
        assertEquals("42", vm.detailState.value.sections.single().id)
        assertTrue(0 in vm.detailState.value.loadedTabs)
    }

    @Test fun `late previous course response cannot overwrite the new course`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val old = CompletableDeferred<List<CourseSection>>()
        val repository = object : MoodleRepository by unused<MoodleRepository>() {
            override suspend fun getCourseDetail(moodleSession: String, courseId: String) =
                if (courseId == "1") old.await() else listOf(CourseSection("2", "New course", emptyList()))
        }
        val vm = MoodleViewModel(repository, user)
        vm.loadCourseDetail("1")
        runCurrent()
        vm.loadCourseDetail("2")
        runCurrent()
        old.complete(listOf(CourseSection("1", "Old course", emptyList())))
        advanceUntilIdle()
        assertEquals("2", vm.detailState.value.sections.single().id)
    }
}
