package com.rozetka.network

import io.ktor.client.HttpClient
import io.ktor.client.call.NoTransformationFoundException
import io.ktor.client.call.body
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import com.rozetka.network.ext.toUserMessage
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Test

private const val ENDPOINT = "https://api.mospolytech.ru/physedjournal/student/7725e58b"

@Serializable
private data class PhysEdJournalResponse(val visits: List<String> = emptyList())

class NoTransformationMessageTest {

    /** Ровно случай со скриншота: сервер отдал HTML-страницу 404 вместо JSON. */
    @Test
    fun `html 404 page is reported as missing data`() = runBlocking {
        val client = clientResponding(
            body = "<!DOCTYPE html><html><body>404 Not Found</body></html>",
            status = HttpStatusCode.NotFound,
            contentType = "text/html",
        )

        val error = runCatching { client.get(ENDPOINT).body<PhysEdJournalResponse>() }
            .exceptionOrNull()

        assert(error is NoTransformationFoundException) { "Ждали NoTransformationFoundException, было: $error" }
        assertEquals("Данные не найдены на сервере.", error!!.toUserMessage())
    }

    @Test
    fun `html 500 page is reported as temporary outage`() = runBlocking {
        val client = clientResponding(
            body = "<html><body>Internal Server Error</body></html>",
            status = HttpStatusCode.InternalServerError,
            contentType = "text/html",
        )

        val error = runCatching { client.get(ENDPOINT).body<PhysEdJournalResponse>() }
            .exceptionOrNull()

        assertEquals("Сервер временно недоступен. Попробуйте позже.", error!!.toUserMessage())
    }

    private fun clientResponding(
        body: String,
        status: HttpStatusCode,
        contentType: String,
    ): HttpClient {
        val engine = MockEngine { respond(body, status, headersOf(HttpHeaders.ContentType, contentType)) }
        return HttpClient(engine) {
            install(ContentNegotiation) { json() }
        }
    }
}
