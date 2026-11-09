package com.rozetka.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpponentTest {
    @Test
    fun `dialogue opponent accepts null status data and avatar`() {
        val opponent = Json.decodeFromString<Opponent>(
            """{"id":"","status":null,"name":"","data":null,"avatar":null}"""
        )
        assertNull(opponent.status)
        assertNull(opponent.data)
        assertNull(opponent.avatar)
        assertEquals("", opponent.id)
    }

    @Test
    fun `dialogue opponent preserves populated fields`() {
        val opponent = Json.decodeFromString<Opponent>(
            """{"id":"42","status":"student","name":"Test","data":"group","avatar":"photo.jpg"}"""
        )
        assertEquals("student", opponent.status)
        assertEquals("group", opponent.data)
        assertEquals("photo.jpg", opponent.avatar)
    }
}
