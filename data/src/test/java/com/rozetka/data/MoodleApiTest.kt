package com.rozetka.data

import com.rozetka.data.moodle.*
import com.rozetka.data.repository.MoodleRepositoryImpl
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class MoodleApiTest {
    @Test fun `account email is requested for the authenticated Moodle user`() = runBlocking {
        val repository = repository { function, fields -> when (function) {
            "core_webservice_get_site_info" -> """{"userid":7}"""
            "core_user_get_users_by_field" -> {
                assertEquals("id", fields["field"])
                assertEquals("7", fields["values[0]"])
                """[{"id":9,"email":"other@example.com"},{"id":7,"email":"student@example.com"}]"""
            }
            else -> error(function)
        } }
        assertEquals("student@example.com", repository.getAccountEmail("rest:test"))
    }

    @Test fun `unavailable Moodle email remains absent`() = runBlocking {
        val repository = repository { function, _ -> when (function) {
            "core_webservice_get_site_info" -> """{"userid":7}"""
            "core_user_get_users_by_field" -> """[{"id":7}]"""
            else -> error(function)
        } }
        assertEquals("", repository.getAccountEmail("rest:test"))
    }

    @Test fun `course grade report explicitly requests the authenticated user instead of all users`() = runBlocking {
        val repository = repository { function, fields -> when (function) {
            "core_webservice_get_site_info" -> """{"userid":7}"""
            "gradereport_user_get_grade_items" -> {
                assertEquals("7", fields["userid"])
                assertEquals("42", fields["courseid"])
                """{"usergrades":[{"userid":7,"gradeitems":[{"itemname":"Task","gradeformatted":"8","rangeformatted":"0–10","percentageformatted":"80%"}]}]}"""
            }
            else -> error(function)
        } }
        val grade = repository.getCourseGrades("rest:test", "42").single()
        assertEquals("Task", grade.name)
        assertEquals("8", grade.grade)
    }

    @Test fun `missing authenticated user id never becomes an all users grade request`() = runBlocking {
        var gradeRequested = false
        val repository = repository { function, _ -> when (function) {
            "core_webservice_get_site_info" -> """{"userid":0}"""
            else -> { gradeRequested = true; error("Must not request grades") }
        } }
        try { repository.getCourseGrades("rest:test", "42"); fail("Expected invalid user ID") }
        catch (_: IllegalArgumentException) { assertFalse(gradeRequested) }
    }

    @Test fun `REST calls encode authentication and structured parameters as form fields`() {
        val api = MoodleApi("rest:secret") { path, fields ->
            assertEquals("/webservice/rest/server.php", path)
            assertEquals("secret", fields["wstoken"])
            assertEquals("json", fields["moodlewsrestformat"])
            assertEquals("core_course_get_contents", fields["wsfunction"])
            assertEquals("42", fields["courseid"])
            "[]"
        }
        assertEquals(0, api.call("core_course_get_contents", mapOf("courseid" to "42")).objects().size)
    }

    @Test fun `old cookies cannot be sent as REST tokens`() {
        var requested = false
        try {
            MoodleApi("old-cookie") { _, _ -> requested = true; "{}" }.siteInfo()
            fail("Expected reauthentication")
        } catch (e: MoodleApiException) { assertEquals("invalidtoken", e.code) }
        assertFalse(requested)
    }

    @Test fun `Moodle JSON errors are not interpreted as empty results`() {
        try {
            MoodleApi("rest:test") { _, _ -> """{"exception":"moodle_exception","errorcode":"invalidtoken","message":"sensitive"}""" }.siteInfo()
            fail("Expected an API error")
        } catch (e: MoodleApiException) {
            assertEquals("invalidtoken", e.code)
            assertFalse(e.message.orEmpty().contains("sensitive"))
        }
    }

    @Test fun `HTML error responses are rejected`() {
        try {
            MoodleApi("rest:test") { _, _ -> "<html>Login</html>" }.siteInfo()
            fail("Expected JSON error")
        } catch (e: MoodleApiException) { assertEquals("invalidresponse", e.code) }
    }

    @Test fun `file tokens stay on the university webservice endpoint`() {
        val api = MoodleApi("rest:secret")
        assertEquals("https://online.mospolytech.ru/webservice/pluginfile.php/1/a?token=secret",
            api.fileUrl("https://online.mospolytech.ru/webservice/pluginfile.php/1/a"))
        for (url in listOf("https://example.com/webservice/pluginfile.php/a", "http://online.mospolytech.ru/webservice/pluginfile.php/a",
            "https://online.mospolytech.ru/mod/page/view.php?id=1")) assertEquals(url, api.fileUrl(url))
    }

    @Test fun `courses come from user enrolments and preserve unavailable progress`() = runBlocking {
        val repository = repository { function, _ -> when (function) {
            "core_webservice_get_site_info" -> """{"userid":7}"""
            "core_enrol_get_users_courses" -> """[{"id":42,"fullname":"Physics","progress":null},{"id":43,"fullname":"Math","progress":25.5}]"""
            else -> error(function)
        } }
        val courses = repository.getCourses("rest:test")
        assertNull(courses[0].progress)
        assertEquals("25%", courses[1].progress)
    }

    @Test fun `course completion uses API state rather than HTML labels`() = runBlocking {
        val repository = repository { function, _ ->
            assertEquals("core_course_get_contents", function)
            """[{"id":1,"name":"Week 1","modules":[{"id":91,"name":"Task","modname":"assign","url":"https://online.mospolytech.ru/mod/assign/view.php?id=91","completiondata":{"state":2}}]}]"""
        }
        val module = repository.getCourseDetail("rest:test", "42").single().modules.single()
        assertEquals("91", module.id)
        assertTrue(module.isCompleted)
    }

    @Test fun `participant pagination has no missing boundary user`() = runBlocking {
        val repository = repository { _, fields ->
            assertEquals("50", fields["options[0][value]"])
            assertEquals("51", fields["options[1][value]"])
            (50..100).joinToString(",", "[", "]") { """{"id":$it,"fullname":"User $it"}""" }
        }
        val (users, next) = repository.getCourseParticipants("rest:test", "42", 1)
        assertEquals(50, users.size)
        assertEquals("99", users.last().id)
        assertTrue(next)
    }

    @Test fun `warning response never reports a successful assignment save`() = runBlocking {
        val repository = repository { _, _ -> """[{"warningcode":"couldnotsave","message":"Rejected"}]""" }
        try { repository.submitAssignmentText("rest:test", "12", "answer"); fail("Expected rejection") }
        catch (e: MoodleApiException) { assertEquals("warning", e.code) }
    }

    @Test fun `quiz answers use process attempt data fields and finish state`() = runBlocking {
        val repository = repository { function, fields ->
            assertEquals("mod_quiz_process_attempt", function)
            assertEquals("1", fields["finishattempt"])
            assertEquals("q12:1_answer", fields["data[0][name]"])
            assertEquals("0", fields["data[0][value]"])
            """{"state":"finished","warnings":[]}"""
        }
        assertTrue(repository.submitQuizAnswers("rest:test", "12", mapOf("q12:1_answer" to "0"), emptyMap(), true))
    }

    @Test fun `assignment submission resolves instance id and explicitly finalizes a draft`() = runBlocking {
        val functions = mutableListOf<String>()
        val repository = repository { function, fields ->
            functions += function
            when (function) {
                "mod_assign_get_assignments" -> """{"courses":[{"id":42,"assignments":[{"id":12,"cmid":91,"submissiondrafts":1,"requiresubmissionstatement":1}]}],"warnings":[]}"""
                "mod_assign_save_submission" -> {
                    assertEquals("12", fields["assignmentid"])
                    assertEquals("2", fields["plugindata[onlinetext_editor][format]"])
                    "[]"
                }
                "mod_assign_submit_for_grading" -> {
                    assertEquals("1", fields["acceptsubmissionstatement"])
                    "[]"
                }
                else -> error(function)
            }
        }
        assertTrue(repository.submitAssignmentText("rest:test", "12", "answer", true))
        assertEquals(listOf("mod_assign_get_assignments", "mod_assign_save_submission", "mod_assign_submit_for_grading"), functions)
    }

    @Test fun `required authorship declaration blocks writes until accepted`() = runBlocking {
        val repository = repository { function, _ ->
            assertEquals("mod_assign_get_assignments", function)
            """{"courses":[{"id":42,"assignments":[{"id":12,"requiresubmissionstatement":1}]}]}"""
        }
        try { repository.submitAssignmentText("rest:test", "12", "answer"); fail("Must accept declaration") }
        catch (e: IllegalStateException) { assertTrue(e.message.orEmpty().contains("авторстве")) }
    }

    @Test fun `monthly deadlines do not include following months and remove multi-day duplicates`() = runBlocking {
        val repository = repository { function, fields ->
            assertEquals("core_calendar_get_calendar_monthly_view", function)
            assertEquals("2026", fields["year"])
            assertEquals("11", fields["month"])
            """{"weeks":[{"days":[{"events":[{"id":5,"name":"Task","timestart":1794000000}]},{"events":[{"id":5,"name":"Task","timestart":1794000000}]}]}]}"""
        }
        val time = java.time.LocalDate.of(2026, 11, 1).atStartOfDay(java.time.ZoneId.systemDefault()).toEpochSecond()
        assertEquals(1, repository.getDeadlines("rest:test", time).size)
    }

    @Test fun `quiz resumes an existing attempt and retains API HTML and all page slots`() = runBlocking {
        val repository = repository { function, fields -> when (function) {
            "mod_quiz_get_user_attempts" -> """{"attempts":[{"id":12,"state":"inprogress"}]}"""
            "mod_quiz_get_attempt_data" -> {
                assertEquals("12", fields["attemptid"])
                if (fields["page"] == "0") """{"nextpage":1,"questions":[{"slot":1,"html":"<input name='q1_answer'>"}]}"""
                else """{"nextpage":-1,"questions":[{"slot":2,"html":"<input name='q2_answer'>"}]}"""
            }
            else -> error("Unexpected call: $function")
        } }
        val attempt = repository.getActiveAttempt("rest:test", "api-quiz:10")
        assertEquals("12", attempt.attemptId)
        assertEquals("1,2", attempt.hiddenInputs["slots"])
        assertEquals("<input name='q1_answer'>", attempt.questions.first().html)
    }

    private fun repository(response: (String, Map<String, String>) -> String) = MoodleRepositoryImpl { credential ->
        MoodleApi(credential) { path, fields ->
            assertEquals("/webservice/rest/server.php", path)
            response(fields.getValue("wsfunction"), fields)
        }
    }
}
