package com.example.a1lab.data.storage.room

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.a1lab.domain.JokeCard

@Database(entities = [JokeCard::class], version = 1, exportSchema = false)
abstract class PunchlineDatabase : RoomDatabase() {
    abstract fun jokeDao(): JokeDao

    companion object {
        @Volatile
        private var instance: PunchlineDatabase? = null

        fun getInstance(context: Context): PunchlineDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PunchlineDatabase::class.java,
                    "punchline.db"
                ).build().also { instance = it }
            }
    }
}
