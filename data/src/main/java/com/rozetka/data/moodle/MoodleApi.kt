package com.rozetka.data.moodle

import kotlinx.serialization.json.*
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder

class MoodleApiException(val code: String, message: String) : com.rozetka.domain.repository.MoodleServiceException(message)

/** Only JSON endpoints. Tokens and passwords travel in POST bodies, never in logs. */
class MoodleApi(
    credential: String,
    private val transport: (String, Map<String, String>) -> String = ::postMoodleForm
) {
    private val token = credential.removePrefix(TOKEN_PREFIX)

    fun call(function: String, args: Map<String, String> = emptyMap()): JsonElement {
        if (token.isBlank() || !credentialIsToken()) {
            throw MoodleApiException("invalidtoken", "Войдите в Moodle заново: теперь используется API-токен.")
        }
        return decode(transport("/webservice/rest/server.php", args + mapOf(
            "wstoken" to token, "wsfunction" to function, "moodlewsrestformat" to "json"
        )))
    }

    private val tokenCredential = credential.startsWith(TOKEN_PREFIX)
    private fun credentialIsToken() = tokenCredential

    fun siteInfo() = call("core_webservice_get_site_info").jsonObject

    /** Attach credentials only to the university's HTTPS web-service file endpoint. */
    fun fileUrl(raw: String): String {
        val uri = URI(raw)
        if (uri.scheme != "https" || uri.host != URI(MoodleConfig.BASE_URL).host) return raw
        if (!uri.path.startsWith("/webservice/pluginfile.php")) return raw
        if (uri.rawQuery?.split('&')?.any { it.substringBefore('=') == "token" } == true) return raw
        return raw + (if (uri.rawQuery == null) "?" else "&") + "token=" + encode(token)
    }

    companion object {
        const val TOKEN_PREFIX = "rest:"

        fun login(username: String, password: String): String {
            val response = decode(postMoodleForm("/login/token.php", mapOf(
                "username" to username, "password" to password, "service" to "moodle_mobile_app"
            ))).jsonObject
            val token = response.text("token")
            if (token.isBlank()) throw MoodleApiException("loginfailed", "Не удалось получить токен Moodle.")
            return TOKEN_PREFIX + token
        }

        internal fun decode(body: String): JsonElement {
            if (body.trimStart().startsWith("<")) {
                throw MoodleApiException("invalidresponse", "Moodle вернул страницу вместо JSON API.")
            }
            val root = try { Json.parseToJsonElement(body) } catch (_: Exception) {
                throw MoodleApiException("invalidresponse", "Moodle вернул ответ вместо JSON API.")
            }
            val error = root as? JsonObject
            val code = error?.text("errorcode").orEmpty()
            if (error != null && (code.isNotBlank() || error["exception"] != null || error["error"] != null)) {
                val message = when (code) {
                    "invalidtoken", "accessexception" -> "Токен Moodle истёк или отозван. Войдите снова."
                    "servicenotavailable", "webservice_access_exception", "wsfunctionnotavailable" ->
                        "Эта функция API недоступна для вашего аккаунта Moodle."
                    "invalidlogin" -> "Неверный логин или пароль Moodle."
                    "nopermissions" -> "Moodle не разрешает вашему аккаунту просматривать эти данные."
                    else -> "Moodle отклонил запрос API (${code.ifBlank { "unknown" }})."
                }
                throw MoodleApiException(code, message)
            }
            return root
        }
    }
}

private fun encode(value: String) = URLEncoder.encode(value, "UTF-8")

private fun postMoodleForm(path: String, fields: Map<String, String>): String {
    val connection = URI(MoodleConfig.BASE_URL + path).toURL().openConnection() as HttpURLConnection
    try {
        connection.requestMethod = "POST"
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 20_000
        connection.readTimeout = 30_000
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
        connection.setRequestProperty("Accept", "application/json")
        val body = fields.entries.joinToString("&") { encode(it.key) + "=" + encode(it.value) }
        connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        if (connection.responseCode !in 200..299) throw IOException("Moodle API HTTP ${connection.responseCode}")
        return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    } finally { connection.disconnect() }
}

internal fun JsonObject.text(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
internal fun JsonObject.number(key: String): Long = text(key).toLongOrNull() ?: 0
internal fun JsonObject.flag(key: String): Boolean = text(key) in setOf("true", "1")
internal fun JsonObject.objectAt(key: String): JsonObject = this[key] as? JsonObject ?: JsonObject(emptyMap())
internal fun JsonObject.list(key: String): List<JsonObject> = this[key].objects()
internal fun JsonElement?.objects(): List<JsonObject> = (this as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()

internal fun MoodleApi.checked(function: String, args: Map<String, String> = emptyMap()): JsonElement {
    val result = call(function, args)
    val warnings = if (result is JsonArray) result else (result as? JsonObject)?.get("warnings") as? JsonArray
    if (warnings != null && warnings.any { (it as? JsonObject)?.containsKey("warningcode") == true }) {
        throw MoodleApiException("warning", "Moodle не выполнил запрос полностью. Обновите данные и попробуйте снова.")
    }
    return result
}
