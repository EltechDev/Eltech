package com.rozetka.data.repository

import com.rozetka.data.moodle.*
import com.rozetka.domain.repository.MoodleRepository
import com.rozetka.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import java.net.URI
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Moodle mobile REST service. There is deliberately no web-page fallback. */
class MoodleRepositoryImpl(
    private val clientFactory: (String) -> MoodleApi = { MoodleApi(it) }
) : MoodleRepository {
    private fun api(credential: String) = clientFactory(credential)
    override suspend fun getAccountEmail(moodleSession: String): String = io {
        val client = api(moodleSession)
        val userId = id(client.siteInfo().text("userid"))
        client.call("core_user_get_users_by_field", mapOf("field" to "id", "values[0]" to userId))
            .objects().firstOrNull { it.text("id") == userId }?.text("email").orEmpty()
    }
    private suspend fun <T> io(block: () -> T): T = withContext(Dispatchers.IO) { block() }
    private fun id(value: String) = value.toLongOrNull()?.takeIf { it > 0 }?.toString()
        ?: throw IllegalArgumentException("Некорректный идентификатор Moodle")
    private fun moduleId(url: String): String = if (url.toLongOrNull() != null) id(url) else {
        val uri = URI(url)
        require(uri.host == URI(MoodleConfig.BASE_URL).host) { "Неизвестный сервер Moodle" }
        id(uri.rawQuery.orEmpty().split('&').firstOrNull { it.startsWith("id=") }?.substringAfter('=') ?: "")
    }
    private fun iso(epoch: Long): String? = epoch.takeIf { it > 0 }?.let {
        Instant.ofEpochSecond(it).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"))
    }

    override suspend fun login(username: String, password: String): String = io {
        val credential = MoodleApi.login(username.trim(), password)
        api(credential).siteInfo()
        credential
    }
    override suspend fun connectToken(token: String): String = io {
        val credential = MoodleApi.TOKEN_PREFIX + token.trim().removePrefix(MoodleApi.TOKEN_PREFIX)
        api(credential).siteInfo()
        credential
    }
    override suspend fun isSessionValid(moodleSession: String): Boolean = io {
        if (!moodleSession.startsWith(MoodleApi.TOKEN_PREFIX)) false else {
            try { api(moodleSession).siteInfo(); true } catch (e: MoodleApiException) {
                if (e.code == "invalidtoken") false else throw e
            }
        }
    }
    override suspend fun getCourses(moodleSession: String): List<MoodleCourse> = io {
        val client = api(moodleSession)
        val user = client.siteInfo().text("userid")
        client.call("core_enrol_get_users_courses", mapOf("userid" to user)).objects().map {
            MoodleCourse(it.text("id"), it.text("fullname"), it.text("categoryname"),
                MoodleConfig.url("/course/view.php?id=" + it.text("id")),
                progress = (it["progress"] as? JsonPrimitive)?.doubleOrNull?.takeIf { n -> n.isFinite() && n >= 0 }
                    ?.let { n -> n.coerceAtMost(100.0).toInt().toString() + "%" })
        }
    }
    override suspend fun getCourseDetail(moodleSession: String, courseId: String): List<CourseSection> = io {
        api(moodleSession).call("core_course_get_contents", mapOf("courseid" to id(courseId))).objects().map { section ->
            val modules = section.list("modules").map { module ->
                CourseModule(module.text("id"), module.text("name"), when (module.text("modname")) {
                    "assign" -> ModuleType.ASSIGN; "quiz" -> ModuleType.QUIZ; "forum" -> ModuleType.FORUM
                    "resource" -> ModuleType.RESOURCE; "folder" -> ModuleType.FOLDER; "page" -> ModuleType.PAGE
                    "url" -> ModuleType.URL; else -> ModuleType.UNKNOWN
                }, module.text("url"), module.objectAt("completiondata").number("state") in 1L..2L,
                    instanceId = module.text("instance").takeIf { it.isNotBlank() })
            }
            CourseSection(section.text("id"), section.text("name"), modules)
        }
    }
    override suspend fun getCourseGrades(moodleSession: String, courseId: String): List<GradeItem> = io {
        val client = api(moodleSession)
        val userId = id(client.siteInfo().text("userid"))
        client.call("gradereport_user_get_grade_items", mapOf("courseid" to id(courseId), "userid" to userId))
            .jsonObject.list("usergrades").flatMap { it.list("gradeitems") }.map {
                GradeItem(it.text("itemname"), it.text("weightformatted"), it.text("gradeformatted"),
                    it.text("rangeformatted"), it.text("percentageformatted"))
            }
    }
    override suspend fun getGradesOverview(moodleSession: String): List<MoodleCourseGrade> = io {
        val client = api(moodleSession)
        val userId = client.siteInfo().text("userid")
        val courses = client.call("core_enrol_get_users_courses", mapOf("userid" to userId)).objects()
            .associate { it.text("id") to it.text("fullname") }
        client.call("gradereport_overview_get_course_grades", mapOf("userid" to userId)).jsonObject.list("grades").map {
            MoodleCourseGrade(it.text("courseid"), courses[it.text("courseid")].orEmpty(),
                grade = it.text("grade"), url = MoodleConfig.url("/grade/report/user/index.php?id=" + it.text("courseid")))
        }
    }
    override suspend fun getCourseParticipants(moodleSession: String, courseId: String, page: Int): Pair<List<ParticipantItem>, Boolean> = io {
        require(page >= 0)
        val result = api(moodleSession).call("core_enrol_get_enrolled_users", mapOf(
            "courseid" to id(courseId), "options[0][name]" to "limitfrom", "options[0][value]" to (page * 50).toString(),
            "options[1][name]" to "limitnumber", "options[1][value]" to "51"
        )).objects()
        result.take(50).map {
            ParticipantItem(it.text("id"), it.text("fullname"), it.text("profileimageurl"),
                it.list("roles").joinToString(", ") { role -> role.text("shortname") }, MoodleClient.humanize(it.number("lastaccess")))
        } to (result.size > 50)
    }

    private fun upcoming(client: MoodleApi, limit: Int, time: Long?): List<MoodleUpcomingItem> {
        val result = client.call("core_calendar_get_action_events_by_timesort", mapOf(
            "timesortfrom" to (time ?: Instant.now().epochSecond).toString(), "limitnum" to limit.coerceIn(1, 100).toString()
        )).jsonObject
        return result.list("events").map { event ->
            val due = event.number("timesort").takeIf { it > 0 } ?: event.number("timestart")
            MoodleUpcomingItem(event.text("id"), event.text("name"), event.objectAt("course").text("fullname"),
                event.text("modulename"), due, MoodleClient.humanize(due),
                event.objectAt("action").text("url").ifBlank { event.text("url") }, due > 0 && due < Instant.now().epochSecond)
        }
    }
    override suspend fun getUpcomingAssignments(moodleSession: String, limit: Int): List<MoodleUpcomingItem> = io {
        upcoming(api(moodleSession), limit, null)
    }
    override suspend fun getDeadlines(moodleSession: String, time: Long?): List<MoodleDeadline> = io {
        val date = Instant.ofEpochSecond(time ?: Instant.now().epochSecond).atZone(ZoneId.systemDefault())
        val month = api(moodleSession).call("core_calendar_get_calendar_monthly_view", mapOf(
            "year" to date.year.toString(), "month" to date.monthValue.toString(), "includenavigation" to "0"
        )).jsonObject
        month.list("weeks").flatMap { it.list("days") }.flatMap { it.list("events") }
            .distinctBy { it.text("id") }.sortedBy { it.number("timestart") }.map {
                MoodleDeadline(it.text("id"), it.objectAt("course").text("fullname"), it.text("name"),
                    MoodleClient.humanize(it.number("timestart")),
                    it.objectAt("action").text("url").ifBlank { it.text("url") }, it.text("modulename").ifBlank { "event" })
            }
    }

    private fun assignments(client: MoodleApi, courseId: String? = null): List<Pair<JsonObject, JsonObject>> {
        val args = if (courseId == null) emptyMap() else mapOf("courseids[0]" to id(courseId))
        return client.checked("mod_assign_get_assignments", args).jsonObject.list("courses")
            .flatMap { course -> course.list("assignments").map { course to it } }
    }
    private fun assignment(client: MoodleApi, value: String): Pair<JsonObject, JsonObject> {
        if (value.toLongOrNull() != null) return assignments(client).firstOrNull { it.second.text("id") == id(value) }
            ?: throw IllegalStateException("Задание не найдено")
        val cmid = moduleId(value)
        val module = client.call("core_course_get_course_module", mapOf("cmid" to cmid)).jsonObject.objectAt("cm")
        return assignments(client, module.text("course")).firstOrNull { it.second.text("cmid") == cmid }
            ?: throw IllegalStateException("Задание не найдено")
    }
    private fun submission(client: MoodleApi, assignmentId: String) = client.call(
        "mod_assign_get_submission_status", mapOf("assignid" to id(assignmentId))
    ).jsonObject
    private fun status(response: JsonObject): AssignmentStatus = when {
        response.objectAt("lastattempt").flag("graded") -> AssignmentStatus.GRADED
        response.objectAt("lastattempt").objectAt("submission").text("status") == "submitted" -> AssignmentStatus.SUBMITTED
        else -> AssignmentStatus.NOT_SUBMITTED
    }
    private fun textEnabled(assignment: JsonObject) = assignment.list("configs").any {
        it.text("plugin") == "onlinetext" && it.text("name") == "enabled" && it.text("value") == "1"
    }
    override suspend fun getAssignments(moodleSession: String, courseId: String): List<MoodleAssignment> = io {
        val client = api(moodleSession)
        assignments(client, courseId).map { (course, assignment) ->
            val response = submission(client, assignment.text("id"))
            MoodleAssignment(assignment.text("id"), courseId, course.text("fullname"), assignment.text("name"),
                MoodleClient.humanize(assignment.number("duedate")), iso(assignment.number("duedate")), status(response),
                response.objectAt("lastattempt").objectAt("submission").text("status"),
                response.objectAt("feedback").text("gradefordisplay"),
                MoodleConfig.url("/mod/assign/view.php?id=" + assignment.text("cmid")),
                response.objectAt("lastattempt").flag("canedit") && textEnabled(assignment))
        }
    }
    override suspend fun getAssignmentDetail(moodleSession: String, assignUrlOrId: String): AssignmentDetail = io {
        val client = api(moodleSession)
        val (course, assignment) = assignment(client, assignUrlOrId)
        val response = submission(client, assignment.text("id"))
        val attempt = response.objectAt("lastattempt")
        val plugins = attempt.objectAt("submission").list("plugins")
        val text = plugins.firstOrNull { it.text("type") == "onlinetext" }?.list("editorfields")
            ?.firstOrNull { it.text("name") == "onlinetext" }?.text("text")
        AssignmentDetail(assignment.text("id"), assignment.text("name"), course.text("fullname"),
            assignment.text("intro"), MoodleClient.humanize(assignment.number("duedate")), iso(assignment.number("duedate")),
            response.objectAt("feedback").text("gradefordisplay"), status(response), text,
            (assignment.list("introattachments") + assignment.list("introfiles")).map {
                AttachmentItem(it.text("filename"), client.fileUrl(it.text("fileurl")))
            }, attempt.flag("canedit") && textEnabled(assignment), textEnabled(assignment),
            MoodleConfig.url("/mod/assign/view.php?id=" + assignment.text("cmid")),
            submissionStatementHtml = assignment.text("submissionstatement").ifBlank { "Подтверждаю самостоятельность выполнения работы." }
                .takeIf { assignment.flag("requiresubmissionstatement") })
    }
    override suspend fun submitAssignmentText(moodleSession: String, assignId: String, text: String, acceptSubmissionStatement: Boolean): Boolean = io {
        require(text.isNotBlank())
        val client = api(moodleSession)
        val assignment = assignment(client, assignId).second
        check(!assignment.flag("requiresubmissionstatement") || acceptSubmissionStatement) {
            "Подтвердите заявление об авторстве перед отправкой."
        }
        client.checked("mod_assign_save_submission", mapOf("assignmentid" to id(assignId),
            "plugindata[onlinetext_editor][text]" to text,
            "plugindata[onlinetext_editor][format]" to "2", "plugindata[onlinetext_editor][itemid]" to "0"))
        if (assignment.flag("submissiondrafts")) {
            client.checked("mod_assign_submit_for_grading", mapOf("assignmentid" to id(assignId),
                "acceptsubmissionstatement" to if (acceptSubmissionStatement) "1" else "0"))
        }
        true
    }

    override suspend fun getNotifications(moodleSession: String): List<MoodleNotification> = io {
        val client = api(moodleSession)
        val user = client.siteInfo().text("userid")
        val all = mutableListOf<MoodleNotification>()
        var offset = 0
        while (true) {
            val page = client.call("message_popup_get_popup_notifications", mapOf("useridto" to user,
                "limit" to "50", "offset" to offset.toString())).jsonObject.list("notifications")
            all += page.map { MoodleNotification(it.text("id"), it.text("subject"), it.text("fullmessagehtml").ifBlank { it.text("fullmessage") },
                MoodleClient.humanize(it.number("timecreated")), it.flag("read"), it.text("contexturl"), it.text("component")) }
            if (page.size < 50) break
            offset += page.size
        }
        all
    }
    override suspend fun markNotificationsRead(moodleSession: String): Boolean = io {
        val client = api(moodleSession)
        client.call("core_message_mark_all_notifications_as_read", mapOf("useridto" to client.siteInfo().text("userid")))
        true
    }
    override suspend fun getForums(moodleSession: String, courseId: String): List<MoodleForum> = io {
        api(moodleSession).call("mod_forum_get_forums_by_courses", mapOf("courseids[0]" to id(courseId))).objects().map {
            MoodleForum(it.text("id"), it.text("name"), courseId,
                MoodleConfig.url("/mod/forum/view.php?id=" + it.text("cmid")), it.text("intro"))
        }
    }
    override suspend fun getForumDiscussions(moodleSession: String, forumId: String): List<ForumDiscussion> = io {
        val client = api(moodleSession)
        val all = mutableListOf<ForumDiscussion>()
        var page = 0
        while (true) {
            val rows = client.checked("mod_forum_get_forum_discussions", mapOf("forumid" to id(forumId),
                "page" to page.toString(), "perpage" to "50")).jsonObject.list("discussions")
            all += rows.map { ForumDiscussion(it.text("discussion"), it.text("name"), it.text("userfullname"),
                it.text("numreplies"), MoodleClient.humanize(it.number("timemodified")),
                MoodleConfig.url("/mod/forum/discuss.php?d=" + it.text("discussion")), it.flag("pinned")) }
            if (rows.size < 50) break
            page++
        }
        all
    }
    override suspend fun getDiscussionPosts(moodleSession: String, discussionId: String): List<ForumPostItem> = io {
        api(moodleSession).checked("mod_forum_get_discussion_posts", mapOf("discussionid" to id(discussionId)))
            .jsonObject.list("posts").map { ForumPostItem(it.text("id"), discussionId, it.text("subject"),
                it.objectAt("author").text("fullname"), MoodleClient.humanize(it.number("timecreated")),
                it.text("message"), it.text("parentid")) }
    }
    override suspend fun replyToDiscussion(moodleSession: String, discussionId: String, postId: String, subject: String, message: String): Boolean = io {
        api(moodleSession).checked("mod_forum_add_discussion_post", mapOf("postid" to id(postId),
            "subject" to subject, "message" to message, "messageformat" to "2"))
        true
    }

    override suspend fun getModuleContentNative(moodleSession: String, moduleUrl: String): ModuleContentNative = io {
        val client = api(moodleSession)
        val cmid = moduleId(moduleUrl)
        val module = client.call("core_course_get_course_module", mapOf("cmid" to cmid)).jsonObject.objectAt("cm")
        val content = client.call("core_course_get_contents", mapOf("courseid" to module.text("course"),
            "options[0][name]" to "cmid", "options[0][value]" to cmid)).objects()
            .flatMap { it.list("modules") }.firstOrNull { it.text("id") == cmid }
            ?: throw IllegalStateException("Материал недоступен через API Moodle")
        val files = mutableListOf<AttachmentItem>()
        val links = mutableListOf<AttachmentItem>()
        var html = content.text("description")
        for (item in content.list("contents")) when (item.text("type")) {
            "file" -> files += AttachmentItem(item.text("filename"), client.fileUrl(item.text("fileurl")))
            "url" -> links += AttachmentItem(item.text("filename").ifBlank { "Открыть ресурс" }, item.text("fileurl"))
            "content" -> html += item.text("content")
        }
        if (module.text("modname") == "page") {
            val page = client.call("mod_page_get_pages_by_courses", mapOf("courseids[0]" to module.text("course")))
                .jsonObject.list("pages").firstOrNull { it.text("coursemodule") == cmid }
            if (page != null) html = page.text("intro") + page.text("content")
        }
        ModuleContentNative(content.text("name"), html, emptyList(), files.distinctBy { it.url }, links)
    }

    private fun quiz(client: MoodleApi, cmid: String): JsonObject {
        val module = client.call("core_course_get_course_module", mapOf("cmid" to id(cmid))).jsonObject.objectAt("cm")
        return client.call("mod_quiz_get_quizzes_by_courses", mapOf("courseids[0]" to module.text("course")))
            .jsonObject.list("quizzes").firstOrNull { it.text("coursemodule") == cmid }
            ?: throw IllegalStateException("Тест недоступен через API")
    }
    override suspend fun getQuizInfoNative(moodleSession: String, quizId: String): QuizInfoNative = io {
        val client = api(moodleSession)
        val quiz = quiz(client, id(quizId))
        val attempts = client.call("mod_quiz_get_user_attempts", mapOf("quizid" to quiz.text("id"), "status" to "all"))
            .jsonObject.list("attempts")
        val access = client.call("mod_quiz_get_quiz_access_information", mapOf("quizid" to quiz.text("id"))).jsonObject
        val active = attempts.firstOrNull { it.text("state") == "inprogress" }
        val attemptAccess = client.call("mod_quiz_get_attempt_access_information", mapOf("quizid" to quiz.text("id"))).jsonObject
        val canStart = access.flag("canattempt") && access["preventaccessreasons"].let { (it as? JsonArray).isNullOrEmpty() } &&
            attemptAccess["preventnewattemptreasons"].let { (it as? JsonArray).isNullOrEmpty() }
        QuizInfoNative(quiz.text("name"), quiz.text("intro"),
            (access["accessrules"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty(),
            attempts.map { QuizAttemptItem(it.text("attempt"), it.text("state"), it.text("sumgrades"), "") },
            active != null || canStart,
            if (active != null) "api-attempt:" + active.text("id") else "api-quiz:" + quiz.text("id"))
    }
    override suspend fun getActiveAttempt(moodleSession: String, attemptUrl: String): ActiveQuizAttempt = io {
        val client = api(moodleSession)
        val attempt = when {
            attemptUrl.startsWith("api-attempt:") -> id(attemptUrl.substringAfter(':'))
            attemptUrl.startsWith("api-quiz:") -> {
                val quizId = id(attemptUrl.substringAfter(':'))
                val existing = client.call("mod_quiz_get_user_attempts", mapOf("quizid" to quizId, "status" to "unfinished"))
                    .jsonObject.list("attempts").firstOrNull { it.text("state") == "inprogress" }
                existing?.text("id") ?: client.checked("mod_quiz_start_attempt", mapOf("quizid" to quizId))
                    .jsonObject.objectAt("attempt").text("id")
            }
            else -> throw IllegalArgumentException("Откройте тест заново через API Moodle")
        }
        val questions = mutableListOf<QuizQuestion>()
        var page = 0L
        do {
            val data = client.checked("mod_quiz_get_attempt_data", mapOf("attemptid" to attempt, "page" to page.toString())).jsonObject
            questions += data.list("questions").map { QuizQuestion(it.text("slot"), it.text("slot"),
                "", "", QuestionType.UNKNOWN, emptyList(), html = it.text("html")) }
            val next = data.number("nextpage")
            check(next == -1L || next > page) { "Moodle вернул некорректную страницу теста" }
            page = next
        } while (page >= 0)
        ActiveQuizAttempt(attempt, "", "", questions, mapOf("slots" to questions.joinToString(",") { it.slot }))
    }
    override suspend fun submitQuizAnswers(moodleSession: String, attemptId: String, answers: Map<String, String>, hiddenInputs: Map<String, String>, isFinish: Boolean): Boolean = io {
        val fields = mutableMapOf("attemptid" to id(attemptId), "finishattempt" to if (isFinish) "1" else "0")
        (hiddenInputs + answers).entries.forEachIndexed { index, entry ->
            fields["data[" + index + "][name]"] = entry.key
            fields["data[" + index + "][value]"] = entry.value
        }
        val result = api(moodleSession).checked("mod_quiz_process_attempt", fields).jsonObject
        if (isFinish) result.text("state") == "finished" else true
    }
}
