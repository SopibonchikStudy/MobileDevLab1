package com.example.a1lab.data

import com.example.a1lab.data.network.JokeResponse
import com.example.a1lab.domain.JokeCategory
import com.example.a1lab.domain.JokeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JokeResponseTest {
    @Test
    fun singleJokeIsMappedToDomainModel() {
        val joke = JokeResponse(
            id = 10,
            category = "Programming",
            type = "single",
            joke = "A single joke",
            safe = true,
            language = "en"
        ).toJokeCard()

        requireNotNull(joke)
        assertEquals(JokeCategory.PROGRAMMING, joke.category)
        assertEquals(JokeType.SINGLE, joke.type)
        assertEquals("A single joke", joke.setup)
        assertNull(joke.punchline)
    }

    @Test
    fun twoPartJokeKeepsSetupAndDelivery() {
        val joke = JokeResponse(
            id = 11,
            category = "misc",
            type = "twopart",
            setup = "Why?",
            delivery = "Because.",
            safe = true,
            language = "en"
        ).toJokeCard()

        requireNotNull(joke)
        assertEquals(JokeCategory.MISC, joke.category)
        assertEquals(JokeType.TWOPART, joke.type)
        assertEquals("Why?", joke.setup)
        assertEquals("Because.", joke.punchline)
    }

    @Test
    fun malformedJokeWithoutTextIsRejected() {
        assertNull(JokeResponse(id = 12, type = "single").toJokeCard())
    }
}
