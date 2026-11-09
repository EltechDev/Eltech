package com.rozetka.network

import com.rozetka.network.ext.toUserMessage
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException

class ErrorMessagesTest {

    private val allMessages = listOf(
        SocketTimeoutException("timeout"),
        UnknownHostException("old-e.mospolytech.ru"),
        IOException("connection reset"),
        SSLHandshakeException("certificate"),
        SerializationException("Unexpected JSON token"),
        IllegalStateException("some internal failure"),
    ).map { it.toUserMessage() }

    @Test
    fun `timeout is explained in plain words`() {
        assertEquals(
            "Сервер не ответил вовремя. Попробуйте ещё раз.",
            SocketTimeoutException("read timed out").toUserMessage(),
        )
    }

    @Test
    fun `offline is explained in plain words`() {
        assertEquals(
            "Нет соединения с интернетом. Проверьте сеть.",
            UnknownHostException("old-e.mospolytech.ru").toUserMessage(),
        )
    }

    @Test
    fun `broken response format is explained in plain words`() {
        assertEquals(
            "Сервер вернул данные в неожиданном формате. Попробуйте позже.",
            SerializationException("Unexpected JSON token at offset 0").toUserMessage(),
        )
    }

    @Test
    fun `unknown failures fall back to a generic phrase`() {
        assertEquals(
            "Не удалось загрузить данные. Попробуйте ещё раз.",
            IllegalStateException("some internal failure").toUserMessage(),
        )
    }

    @Test
    fun `technical details never reach the ui`() {
        val leaks = listOf("Exception", "io.ktor", "com.rozetka", "http", "FAQ", "reflection")
        allMessages.forEach { message ->
            leaks.forEach { leak ->
                assertFalse(
                    "Сообщение для пользователя содержит техническую деталь «$leak»: $message",
                    message.contains(leak, ignoreCase = true),
                )
            }
        }
    }
}
