package com.rozetka.epolitech.weights

import java.security.MessageDigest

internal fun notificationAccountKey(token: String): String =
    MessageDigest.getInstance("SHA-256").digest(token.toByteArray())
        .joinToString("") { "%02x".format(it) }
