package com.example.a1lab.data.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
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
    val jokeCount: Int
)

data class BackupState(
    val external: BackupInfo? = null,
    val internal: BackupInfo? = null
)

/**
 * Аналог LocalFilesStore из примера: внешний файл в Downloads/Punchline
 * и внутренняя копия в filesDir, которую создаём перед удалением внешнего файла.
 */
class JokeBackupRepository(private val context: Context) {
    private val resolver = context.applicationContext.contentResolver
    private val internalFile = File(context.applicationContext.filesDir, INTERNAL_FILE_NAME)

    suspend fun inspect(requestedName: String): BackupState = withContext(Dispatchers.IO) {
        val name = normalize(requestedName)
        BackupState(externalInfo(name), internalInfo())
    }

    suspend fun createBackup(jokes: List<JokeCard>, requestedName: String): BackupInfo =
        withContext(Dispatchers.IO) {
            val name = normalize(requestedName)
            writeExternal(name, JokeBackupCodec.encode(jokes).toByteArray())
            val info = externalInfo(name) ?: throw IOException("Backup file was not created")
            if (!internalFile.delete() && internalFile.exists()) {
                deleteExternal(name)
                throw IOException("Cannot delete internal backup")
            }
            info
        }

    suspend fun deleteExternalKeepingInternal(requestedName: String) = withContext(Dispatchers.IO) {
        val name = normalize(requestedName)
        readExternal(name)?.let { bytes ->
            internalFile.writeBytes(bytes)
            deleteExternal(name)
        }
    }

    suspend fun restore(requestedName: String): List<JokeCard>? = withContext(Dispatchers.IO) {
        val name = normalize(requestedName)
        val internalBytes = internalFile.takeIf(File::exists)?.readBytes()
        val bytes = internalBytes ?: readExternal(name) ?: return@withContext null
        writeExternal(name, bytes)
        if (internalBytes != null) internalFile.delete()
        JokeBackupCodec.decode(bytes)
    }

    private fun writeExternal(fileName: String, bytes: ByteArray) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            externalUri(fileName)?.let { resolver.delete(it, null, null) }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                put(MediaStore.MediaColumns.RELATIVE_PATH, STORAGE_RELATIVE_PATH)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(DOWNLOADS_URI, values)
                ?: throw IOException("MediaStore rejected the backup file")
            try {
                resolver.openOutputStream(uri, "w")?.use { it.write(bytes) }
                    ?: throw IOException("Cannot open backup stream")
                resolver.update(uri, ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }, null, null)
            } catch (error: Exception) {
                resolver.delete(uri, null, null)
                throw error
            }
        } else {
            externalFile(fileName).apply {
                parentFile?.mkdirs()
                writeBytes(bytes)
            }
        }
    }

    private fun readExternal(fileName: String): ByteArray? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            externalUri(fileName)?.let { uri -> resolver.openInputStream(uri)?.use { it.readBytes() } }
        } else {
            externalFile(fileName).takeIf(File::exists)?.readBytes()
        }

    private fun deleteExternal(fileName: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            externalUri(fileName)?.let { resolver.delete(it, null, null) }
        } else {
            externalFile(fileName).delete()
        }
    }

    private fun externalInfo(fileName: String): BackupInfo? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val uri = externalUri(fileName) ?: return null
            val bytes = readExternal(fileName) ?: return null
            val modified = resolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.DATE_MODIFIED),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) * 1000 else System.currentTimeMillis()
            } ?: System.currentTimeMillis()
            return info(fileName, "Downloads/$SUBDIRECTORY/$fileName", bytes, modified)
        }
        return externalFile(fileName).takeIf(File::exists)?.let(::fileInfo)
    }

    private fun externalUri(fileName: String): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?"
        val arguments = arrayOf(fileName, STORAGE_RELATIVE_PATH)
        return resolver.query(
            DOWNLOADS_URI,
            arrayOf(MediaStore.MediaColumns._ID),
            selection,
            arguments,
            null
        )?.use { cursor ->
            if (!cursor.moveToFirst()) null else {
                DOWNLOADS_URI.buildUpon()
                    .appendPath(cursor.getLong(0).toString())
                    .build()
            }
        }
    }

    private fun externalFile(fileName: String): File {
        @Suppress("DEPRECATION")
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        return File(File(downloads, SUBDIRECTORY), fileName)
    }

    private fun internalInfo(): BackupInfo? = internalFile.takeIf(File::exists)?.let(::fileInfo)

    private fun fileInfo(file: File): BackupInfo =
        info(file.name, "files/${file.name}", file.readBytes(), file.lastModified())

    private fun info(fileName: String, location: String, bytes: ByteArray, modified: Long): BackupInfo {
        val count = runCatching { JokeBackupCodec.decode(bytes).size }.getOrDefault(0)
        return BackupInfo(fileName, location, bytes.size.toLong(), modified, count)
    }

    private fun normalize(requestedName: String) = JokeBackupCodec.normalizeFileName(requestedName)

    private companion object {
        const val INTERNAL_FILE_NAME = "backup.txt"
        const val SUBDIRECTORY = "Punchline"
        val STORAGE_RELATIVE_PATH = "${Environment.DIRECTORY_DOWNLOADS}/$SUBDIRECTORY/"
        @RequiresApi(Build.VERSION_CODES.Q)
        val DOWNLOADS_URI: Uri = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    }
}
