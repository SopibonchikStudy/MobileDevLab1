package com.example.a1lab.data.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.a1lab.domain.JokeCard
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class BackupInfo(
    val fileName: String,
    val location: String,
    val sizeBytes: Long,
    val createdAtMillis: Long,
    val jokeCount: Int,
    val isInternal: Boolean
)

data class BackupSnapshot(
    val external: BackupInfo? = null,
    val internal: BackupInfo? = null
)

data class RestoredBackup(
    val info: BackupInfo,
    val jokes: List<JokeCard>
)

/**
 * Внешняя копия записывается в общедоступный Downloads/Punchline, а страховочная —
 * во внутренний filesDir приложения. Текстовый файл содержит заголовок и JSON-полезную нагрузку.
 */
class JokeBackupRepository(private val context: Context) {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val internalFile = File(appContext.filesDir, INTERNAL_FILE_NAME)

    suspend fun inspect(requestedName: String): BackupSnapshot = withContext(Dispatchers.IO) {
        BackupSnapshot(
            external = externalInfo(normalizeFileName(requestedName)),
            internal = internalInfo()
        )
    }

    suspend fun createBackup(jokes: List<JokeCard>, requestedName: String): BackupInfo = withContext(Dispatchers.IO) {
        val fileName = normalizeFileName(requestedName)
        val bytes = JokeBackupCodec.encode(jokes).toByteArray(Charsets.UTF_8)
        // The first external copy also becomes the fallback if the user later deletes it.
        writeInternal(bytes)
        val info = writeExternal(fileName, bytes)
        info
    }

    /**
     * Перед удалением внешнего файла его байты сохраняются во внутреннем хранилище.
     * Возвращаемая информация всегда указывает на внутреннюю копию для восстановления.
     */
    suspend fun deleteExternalKeepingInternal(requestedName: String): BackupInfo? = withContext(Dispatchers.IO) {
        val fileName = normalizeFileName(requestedName)
        val externalBytes = readExternal(fileName)
        if (externalBytes != null) {
            writeInternal(externalBytes)
            deleteExternal(fileName)
        }
        internalInfo()
    }

    suspend fun restore(requestedName: String): RestoredBackup? = withContext(Dispatchers.IO) {
        val fileName = normalizeFileName(requestedName)
        val internalBytes = internalFile.takeIf(File::exists)?.readBytes()
        if (internalBytes != null) {
            val external = writeExternal(fileName, internalBytes)
            val jokes = runCatching { decode(internalBytes) }.getOrDefault(emptyList())
            return@withContext RestoredBackup(external, jokes)
        }

        val externalBytes = readExternal(fileName) ?: return@withContext null
        val external = externalInfo(fileName) ?: return@withContext null
        RestoredBackup(external, runCatching { decode(externalBytes) }.getOrDefault(emptyList()))
    }

    private fun decode(bytes: ByteArray): List<JokeCard> = JokeBackupCodec.decode(bytes)

    private fun normalizeFileName(requestedName: String): String {
        return JokeBackupCodec.normalizeFileName(requestedName)
    }

    private fun writeExternal(fileName: String, bytes: ByteArray): BackupInfo {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            writeWithMediaStore(fileName, bytes)
        } else {
            @Suppress("DEPRECATION")
            val directory = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), SUBDIRECTORY)
            if (!directory.exists() && !directory.mkdirs()) throw IOException("Cannot create ${directory.absolutePath}")
            File(directory, fileName).writeBytes(bytes)
        }
        return externalInfo(fileName) ?: throw IOException("Backup file was not created")
    }

    private fun writeWithMediaStore(fileName: String, bytes: ByteArray) {
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val existing = findMedia(fileName)
        if (existing != null) resolver.delete(existing, null, null)

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "$SUBDIRECTORY/")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: throw IOException("MediaStore rejected the backup file")
        try {
            resolver.openOutputStream(uri, "w")?.use { it.write(bytes) } ?: throw IOException("Cannot open backup stream")
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (error: Exception) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    private fun readExternal(fileName: String): ByteArray? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val uri = findMedia(fileName) ?: return null
            return resolver.openInputStream(uri)?.use { it.readBytes() }
        }
        @Suppress("DEPRECATION")
        val file = File(File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), SUBDIRECTORY), fileName)
        return if (file.exists()) file.readBytes() else null
    }

    private fun deleteExternal(fileName: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            findMedia(fileName)?.let { resolver.delete(it, null, null) }
        } else {
            @Suppress("DEPRECATION")
            File(File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), SUBDIRECTORY), fileName).delete()
        }
    }

    private fun externalInfo(fileName: String): BackupInfo? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val selection = "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?"
            val arguments = arrayOf(fileName, "$SUBDIRECTORY/")
            val projection = arrayOf(MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.DATE_MODIFIED)
            resolver.query(collection, projection, selection, arguments, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return null
                val size = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE))
                val modified = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED))
                val bytes = readExternal(fileName) ?: return null
                val count = runCatching { decode(bytes) }.getOrDefault(emptyList()).size
                return BackupInfo(
                    fileName = fileName,
                    location = "Downloads/$SUBDIRECTORY/$fileName",
                    sizeBytes = size,
                    createdAtMillis = modified * 1000,
                    jokeCount = count,
                    isInternal = false
                )
            }
        } else {
            @Suppress("DEPRECATION")
            val file = File(File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), SUBDIRECTORY), fileName)
            if (file.exists()) return fileInfo(file, internal = false)
        }
        return null
    }

    private fun findMedia(fileName: String): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?"
        val arguments = arrayOf(fileName, "$SUBDIRECTORY/")
        resolver.query(collection, arrayOf(MediaStore.MediaColumns._ID), selection, arguments, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                return collection.buildUpon()
                    .appendPath(cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)).toString())
                    .build()
            }
        }
        return null
    }

    private fun writeInternal(bytes: ByteArray) {
        internalFile.parentFile?.mkdirs()
        internalFile.writeBytes(bytes)
    }

    private fun internalInfo(): BackupInfo? {
        if (!internalFile.exists()) return null
        return fileInfo(internalFile, internal = true)
    }

    private fun fileInfo(file: File, internal: Boolean): BackupInfo {
        val count = runCatching { decode(file.readBytes()) }.getOrDefault(emptyList()).size
        return BackupInfo(
            fileName = file.name,
            location = if (internal) "files/${file.name}" else "Downloads/$SUBDIRECTORY/${file.name}",
            sizeBytes = file.length(),
            createdAtMillis = file.lastModified(),
            jokeCount = count,
            isInternal = internal
        )
    }

    companion object {
        const val DEFAULT_FILE_NAME = JokeBackupCodec.DEFAULT_FILE_NAME
        private const val INTERNAL_FILE_NAME = "punchline_restore_backup.txt"
        private const val SUBDIRECTORY = "Punchline"
    }
}
