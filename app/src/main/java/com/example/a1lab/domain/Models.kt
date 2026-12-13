package com.example.a1lab.domain

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode { SYSTEM, LIGHT, DARK }
@Serializable
enum class LanguageMode { SYSTEM, RU, EN }

@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val fontScale: Float = 1f,
    val language: LanguageMode = LanguageMode.SYSTEM,
    val backupFileName: String = "punchline_backup.txt"
)

@Serializable
data class UserProfile(
    val login: String,
    val displayName: String,
    val age: Int? = null,
    val avatar: String = "smile"
)

@Serializable
@Entity(tableName = "jokes")
data class JokeCard(
    @PrimaryKey
    val id: Int,
    val category: JokeCategory,
    val type: JokeType,
    val setup: String,
    val punchline: String?,
    val safe: Boolean,
    val language: String,
    val wordCount: Int
)

@Serializable
data class PasswordCredentials(
    val saltHex: String,
    val hashHex: String
)

@Serializable
data class RegisteredAccount(
    val profile: UserProfile,
    val credentials: PasswordCredentials
)

@Serializable
data class PunchlineState(
    val profile: UserProfile,
    val settings: AppSettings,
    val jokes: List<JokeCard>
)

@Serializable
enum class JokeCategory { PROGRAMMING, MISC, DARK, PUN, SPOOKY, CHRISTMAS, UNKNOWN }

@Serializable
enum class JokeType { SINGLE, TWOPART, UNKNOWN }

sealed interface ValidationResult {
    data object Valid : ValidationResult
    data class Invalid(val message: String) : ValidationResult
}

