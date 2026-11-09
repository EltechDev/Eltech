package com.rozetka.data.moodle

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object MoodleConfig {
    const val BASE_URL = "https://online.mospolytech.ru"
    fun url(path: String): String = BASE_URL + (if (path.startsWith("/")) path else "/" + path)
}

/** Date formatting only; all networking is handled by MoodleApi. */
class MoodleClient private constructor() {
    companion object {
        private val MONTHS = mapOf(
            "января" to 1, "февраля" to 2, "марта" to 3, "апреля" to 4, "мая" to 5, "июня" to 6,
            "июля" to 7, "августа" to 8, "сентября" to 9, "октября" to 10, "ноября" to 11, "декабря" to 12
        )

        /** «12 ноября 2026, 23:59» / «12.11.2026 23:59» / «12 ноября 2026» → LocalDateTime. */
        fun parseRussianDate(raw: String?): LocalDateTime? {
            val text = raw?.trim()?.replace('\u00a0', ' ') ?: return null
            if (text.isEmpty()) return null

            Regex("(\\d{1,2})\\s+([а-яА-ЯёЁ]+)\\s+(\\d{4})(?:[,\\s]+(\\d{1,2}):(\\d{2}))?")
                .find(text)?.let { m ->
                    val day = m.groupValues[1].toIntOrNull() ?: return@let
                    val month = MONTHS[m.groupValues[2].lowercase()] ?: return@let
                    val year = m.groupValues[3].toIntOrNull() ?: return@let
                    val hour = m.groupValues[4].toIntOrNull() ?: 23
                    val minute = m.groupValues[5].toIntOrNull() ?: 59
                    return LocalDateTime.of(year, month, day, hour, minute)
                }

            Regex("(\\d{1,2})\\.(\\d{1,2})\\.(\\d{4})(?:\\s+(\\d{1,2}):(\\d{2}))?")
                .find(text)?.let { m ->
                    val day = m.groupValues[1].toIntOrNull() ?: return@let
                    val month = m.groupValues[2].toIntOrNull() ?: return@let
                    val year = m.groupValues[3].toIntOrNull() ?: return@let
                    val hour = m.groupValues[4].toIntOrNull() ?: 23
                    val minute = m.groupValues[5].toIntOrNull() ?: 59
                    return LocalDateTime.of(year, month, day, hour, minute)
                }
            return null
        }

        fun toIso(date: LocalDateTime?): String? =
            date?.format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"))

        /** «Сегодня, 23:59» / «Завтра» → текст для бейджа. */
        fun humanize(epochSeconds: Long?): String {
            if (epochSeconds == null || epochSeconds <= 0) return ""
            val zoned = Instant.ofEpochSecond(epochSeconds).atZone(ZoneId.systemDefault())
            val date = zoned.toLocalDate()
            val today = LocalDateTime.now().toLocalDate()
            val time = zoned.format(DateTimeFormatter.ofPattern("HH:mm"))
            val withDate = zoned.format(DateTimeFormatter.ofPattern("d MMMM, HH:mm"))
            return when {
                date == today -> "Сегодня, $time"
                date == today.plusDays(1) -> "Завтра, $time"
                date == today.minusDays(1) -> "Вчера, $time"
                date.year == today.year -> withDate
                else -> zoned.format(DateTimeFormatter.ofPattern("d MMMM yyyy"))
            }
        }
    }
}
