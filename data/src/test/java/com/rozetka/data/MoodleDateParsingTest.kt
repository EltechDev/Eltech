package com.rozetka.data

import com.rozetka.data.moodle.MoodleClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/**
 * Разбор дат из HTML/календаря СДО. Тесты офлайновые — сеть не нужна.
 */
class MoodleDateParsingTest {

    @Test
    fun `parses russian date with time`() {
        val parsed = MoodleClient.parseRussianDate("Срок сдачи: 12 ноября 2026, 23:59")
        assertEquals(LocalDateTime.of(2026, 11, 12, 23, 59), parsed)
    }

    @Test
    fun `parses russian date without time as end of day`() {
        val parsed = MoodleClient.parseRussianDate("5 мая 2026")
        assertEquals(LocalDateTime.of(2026, 5, 5, 23, 59), parsed)
    }

    @Test
    fun `parses numeric date`() {
        val parsed = MoodleClient.parseRussianDate("18.10.2026 14:30")
        assertEquals(LocalDateTime.of(2026, 10, 18, 14, 30), parsed)
    }

    @Test
    fun `returns null for text without date`() {
        assertNull(MoodleClient.parseRussianDate("Нет срока сдачи"))
        assertNull(MoodleClient.parseRussianDate(""))
        assertNull(MoodleClient.parseRussianDate(null))
    }

    @Test
    fun `ignores non breaking spaces`() {
        val parsed = MoodleClient.parseRussianDate("12\u00a0ноября\u00a02026, 09:05")
        assertEquals(LocalDateTime.of(2026, 11, 12, 9, 5), parsed)
    }

    @Test
    fun `formats iso for sorting`() {
        val iso = MoodleClient.toIso(LocalDateTime.of(2026, 1, 9, 8, 7))
        assertEquals("2026-01-09T08:07", iso)
        assertNull(MoodleClient.toIso(null))
    }

    @Test
    fun `humanize handles zero and null`() {
        assertEquals("", MoodleClient.humanize(null))
        assertEquals("", MoodleClient.humanize(0))
    }

    @Test
    fun `humanize marks today`() {
        val noonToday = LocalDateTime.now()
            .withHour(12).withMinute(0).withSecond(0).withNano(0)
            .atZone(java.time.ZoneId.systemDefault())
            .toEpochSecond()
        val text = MoodleClient.humanize(noonToday)
        assertTrue("Ожидали «Сегодня», получили: $text", text.startsWith("Сегодня"))
    }
}
