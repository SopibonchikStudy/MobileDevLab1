package com.example.a1lab.data.storage.room

import com.example.a1lab.domain.JokeCard
import kotlinx.coroutines.flow.Flow

class RoomJokeRepository(private val dao: JokeDao) {
    fun observeAll(): Flow<List<JokeCard>> = dao.observeAll()

    suspend fun getAll(): List<JokeCard> = dao.getAll()

    suspend fun insertAll(jokes: List<JokeCard>) = dao.insertAll(jokes)

    suspend fun update(joke: JokeCard) = dao.update(joke)

    suspend fun delete(joke: JokeCard) = dao.delete(joke)

    suspend fun replaceAll(jokes: List<JokeCard>) = dao.replaceAll(jokes)

    suspend fun clear() = dao.deleteAll()
}
