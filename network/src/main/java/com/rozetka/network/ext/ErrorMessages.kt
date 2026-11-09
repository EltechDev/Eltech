package com.rozetka.network.ext

import android.util.Log
import io.ktor.client.call.NoTransformationFoundException
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.ServerResponseException
import io.ktor.serialization.ContentConvertException
import kotlinx.serialization.SerializationException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

private const val ERROR_TAG = "EltechError"

/** Код ответа из сообщения Ktor вида «Response status `404 Not Found`». */
private fun String.httpStatus(): Int? =
    Regex("Response status `(\\d{3})").find(this)?.groupValues?.getOrNull(1)?.toIntOrNull()

/**
 * У `NoTransformationFoundException` статус ответа не публикуется полем, поэтому достаём код
 * из его сообщения — этого хватает, чтобы отличить «нет данных» от «сервер лёг».
 */
private fun noTransformationMessage(raw: String?): String {
    val status = raw?.httpStatus()
    return when {
        status == 401 || status == 403 -> "Сессия истекла. Войдите в аккаунт заново."
        status == 404 -> "Данные не найдены на сервере."
        status != null && status in 500..599 -> "Сервер временно недоступен. Попробуйте позже."
        else -> "Сервер вернул неожиданный ответ. Попробуйте позже."
    }
}

/**
 * Текст ошибки для UI.
 *
 * На экран никогда не попадает `Throwable.message`: там имена классов, заголовки ответа и
 * ссылки на FAQ Ktor. Технические детали уходят в logcat, пользователь видит короткую фразу
 * и кнопку «Попробовать снова».
 */
fun Throwable.toUserMessage(): String {
    Log.e(ERROR_TAG, "request failed: ${this::class.java.name}", this)
    return when (this) {
        is NoTransformationFoundException -> noTransformationMessage(message)

        is ClientRequestException -> when (response.status.value) {
            401, 403 -> "Сессия истекла. Войдите в аккаунт заново."
            404 -> "Данные не найдены на сервере."
            408, 429 -> "Сервер перегружен. Попробуйте позже."
            else -> "Запрос отклонён сервером (код ${response.status.value})."
        }

        is ServerResponseException -> "Сервер временно недоступен. Попробуйте позже."
        is ResponseException -> "Сервер ответил с ошибкой (код ${response.status.value})."

        is HttpRequestTimeoutException, is SocketTimeoutException ->
            "Сервер не ответил вовремя. Попробуйте ещё раз."

        is UnknownHostException, is ConnectException ->
            "Нет соединения с интернетом. Проверьте сеть."

        is SSLException -> "Не удалось установить защищённое соединение. Попробуйте позже."

        is ContentConvertException, is SerializationException ->
            "Сервер вернул данные в неожиданном формате. Попробуйте позже."

        is IOException -> "Проблема с сетью. Проверьте подключение и попробуйте ещё раз."

        else -> "Не удалось загрузить данные. Попробуйте ещё раз."
    }
}
