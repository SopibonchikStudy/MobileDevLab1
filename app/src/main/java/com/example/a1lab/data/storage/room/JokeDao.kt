package com.example.a1lab.data.storage.room

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.a1lab.domain.JokeCard
import kotlinx.coroutines.flow.Flow

@Dao
interface JokeDao {
    @Query("SELECT * FROM jokes ORDER BY id")
    fun observeAll(): Flow<List<JokeCard>>

    @Query("SELECT * FROM jokes ORDER BY id")
    suspend fun getAll(): List<JokeCard>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(jokes: List<JokeCard>)

    @Update
    suspend fun update(joke: JokeCard)

    @Delete
    suspend fun delete(joke: JokeCard)

    @Query("DELETE FROM jokes")
    @Transaction
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAll(jokes: List<JokeCard>) {
        deleteAll()
        insertAll(jokes)
    }
}
