package com.rozetka.domain.repository

/** A service error whose message is safe to show to the user. */
open class MoodleServiceException(message: String) : IllegalStateException(message)
