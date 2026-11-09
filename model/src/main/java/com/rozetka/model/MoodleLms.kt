package com.rozetka.model

import kotlinx.serialization.Serializable

/**
 * Задание курса LMS (mod_assign) с состоянием сдачи и оценкой.
 */
@Serializable
data class MoodleAssignment(
    val id: String,
    val courseId: String,
    val courseName: String,
    val name: String,
    val dueText: String? = null,
    /** yyyy-MM-dd'T'HH:mm — для сортировки; null, если срок не задан. */
    val dueDate: String? = null,
    val status: AssignmentStatus = AssignmentStatus.UNKNOWN,
    val submission: String? = null,
    val grade: String? = null,
    val url: String = "",
    val canSubmit: Boolean = false
)

enum class AssignmentStatus {
    NOT_SUBMITTED, SUBMITTED, GRADED, UNKNOWN
}

@Serializable
data class AssignmentDetail(
    val id: String,
    val name: String,
    val courseName: String = "",
    val descriptionHtml: String = "",
    val dueText: String? = null,
    val dueDate: String? = null,
    val gradeText: String? = null,
    val status: AssignmentStatus = AssignmentStatus.UNKNOWN,
    val submissionText: String? = null,
    val attachments: List<AttachmentItem> = emptyList(),
    val canSubmit: Boolean = false,
    val isTextSubmission: Boolean = false,
    val url: String = "",
    val submissionStatementHtml: String? = null
)

/**
 * Событие из календаря LMS (дедлайны заданий, тесты, форумы).
 */
@Serializable
data class MoodleEventItem(
    val id: String,
    val name: String,
    val courseName: String? = null,
    val moduleType: String = "",
    val dueEpoch: Long? = null,
    val dueText: String? = null,
    val url: String = "",
    val isOverdue: Boolean = false,
    val icon: String? = null
)

@Serializable
data class MoodleCourseGrade(
    val courseId: String,
    val courseName: String,
    val grade: String? = null,
    val maxGrade: String? = null,
    val percentage: String? = null,
    val url: String = ""
)

@Serializable
data class MoodleNotification(
    val id: String,
    val subject: String,
    val body: String = "",
    val timeText: String = "",
    val isRead: Boolean = false,
    val url: String? = null,
    val component: String? = null
)

@Serializable
data class MoodleForum(
    val id: String,
    val name: String,
    val courseId: String = "",
    val url: String = "",
    val intro: String? = null
)

@Serializable
data class ForumDiscussion(
    val id: String,
    val subject: String,
    val author: String = "",
    val replies: String = "",
    val lastPost: String = "",
    val url: String = "",
    val isPinned: Boolean = false
)

@Serializable
data class ForumPostItem(
    val id: String,
    val discussionId: String = "",
    val subject: String = "",
    val author: String = "",
    val timeText: String = "",
    val messageHtml: String = "",
    val parentId: String? = null
)

/**
 * Ближайшая сдача (задание/тест) — то, что реально «горит».
 */
@Serializable
data class MoodleUpcomingItem(
    val id: String,
    val name: String,
    val courseName: String,
    val kind: String,
    val dueEpoch: Long? = null,
    val dueText: String = "",
    val url: String = "",
    val isOverdue: Boolean = false
)
