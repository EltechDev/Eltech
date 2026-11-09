package com.rozetka.presentation.ui.moodle

import com.rozetka.domain.repository.MoodleServiceException
import com.rozetka.network.ext.toUserMessage

/** Show only intentional service messages; TLS/network exceptions go through the error mapper. */
internal fun Throwable.toMoodleMessage(): String =
    if (this is MoodleServiceException) message ?: "Ошибка API Moodle" else toUserMessage()
