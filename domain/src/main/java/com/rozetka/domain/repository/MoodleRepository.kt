package com.rozetka.domain.repository

import com.rozetka.model.ActiveQuizAttempt
import com.rozetka.model.AssignmentDetail
import com.rozetka.model.CourseSection
import com.rozetka.model.ForumDiscussion
import com.rozetka.model.ForumPostItem
import com.rozetka.model.GradeItem
import com.rozetka.model.ModuleContentNative
import com.rozetka.model.MoodleAssignment
import com.rozetka.model.MoodleCourse
import com.rozetka.model.MoodleCourseGrade
import com.rozetka.model.MoodleForum
import com.rozetka.model.MoodleNotification
import com.rozetka.model.MoodleUpcomingItem
import com.rozetka.model.ParticipantItem
import com.rozetka.model.QuizInfoNative
import com.rozetka.model.MoodleDeadline

interface MoodleRepository {
    suspend fun getAccountEmail(moodleSession: String): String
    suspend fun login(username: String, password: String): String
    suspend fun connectToken(token: String): String
    suspend fun getDeadlines(moodleSession: String, time: Long? = null): List<MoodleDeadline>
    suspend fun getCourses(moodleSession: String): List<MoodleCourse>
    suspend fun getCourseDetail(moodleSession: String, courseId: String): List<CourseSection>
    suspend fun getCourseGrades(moodleSession: String, courseId: String): List<GradeItem>
    suspend fun getCourseParticipants(moodleSession: String, courseId: String, page: Int = 0): Pair<List<ParticipantItem>, Boolean>
    suspend fun getModuleContentNative(moodleSession: String, moduleUrl: String): ModuleContentNative
    suspend fun getQuizInfoNative(moodleSession: String, quizId: String): QuizInfoNative
    suspend fun getActiveAttempt(moodleSession: String, attemptUrl: String): ActiveQuizAttempt?
    suspend fun submitQuizAnswers(
        moodleSession: String,
        attemptId: String,
        answers: Map<String, String>,
        hiddenInputs: Map<String, String>,
        isFinish: Boolean = false
    ): Boolean

    /** Сессия Moodle ещё действует (не истекла и не отозвана). */
    suspend fun isSessionValid(moodleSession: String): Boolean

    /** Задания курса с состоянием сдачи и оценкой (mod_assign). */
    suspend fun getAssignments(moodleSession: String, courseId: String): List<MoodleAssignment>

    /** Ближайшие сдачи по всем курсам (AJAX-календарь Moodle). */
    suspend fun getUpcomingAssignments(moodleSession: String, limit: Int = 40): List<MoodleUpcomingItem>

    /** Карточка задания: описание, срок, сдача, вложения. */
    suspend fun getAssignmentDetail(moodleSession: String, assignUrlOrId: String): AssignmentDetail?

    /** Отправка задания онлайн-текстом. */
    suspend fun submitAssignmentText(moodleSession: String, assignId: String, text: String, acceptSubmissionStatement: Boolean = false): Boolean

    /** Сводка оценок по всем курсам. */
    suspend fun getGradesOverview(moodleSession: String): List<MoodleCourseGrade>

    /** Уведомления Moodle. */
    suspend fun getNotifications(moodleSession: String): List<MoodleNotification>

    suspend fun markNotificationsRead(moodleSession: String): Boolean

    /** Форумы курса. */
    suspend fun getForums(moodleSession: String, courseId: String): List<MoodleForum>

    suspend fun getForumDiscussions(moodleSession: String, forumId: String): List<ForumDiscussion>

    suspend fun getDiscussionPosts(moodleSession: String, discussionId: String): List<ForumPostItem>

    suspend fun replyToDiscussion(
        moodleSession: String,
        discussionId: String,
        postId: String,
        subject: String,
        message: String
    ): Boolean
}
