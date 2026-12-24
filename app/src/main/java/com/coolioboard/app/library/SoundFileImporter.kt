package com.coolioboard.app.library

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.coolioboard.app.model.SoundFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

sealed interface ImportOutcome {
    data class Success(
        val displayName: String,
        val generatedFileName: String,
        val format: SoundFormat,
        val durationMs: Long
    ) : ImportOutcome

    /** Extension isn't .mp3/.wav, or the file doesn't decode as audio at all. */
    data class Unsupported(val originalLabel: String) : ImportOutcome

    /** Picker URI couldn't be opened/read (revoked permission, I/O error, etc.). */
    data class Unreadable(val originalLabel: String, val reason: String) : ImportOutcome
}

/**
 * Copies a sound the user picked via Storage Access Framework into this app's
 * private storage (`filesDir/sounds/<uuid>.<ext>`), so the sound keeps working
 * after the picker's temporary read grant disappears and after app/device
 * restarts. Only handles files and bytes — nothing here knows about the
 * in-memory library list or about playback.
 */
class SoundFileImporter(private val context: Context) {

    private val soundsDir: File = File(context.filesDir, "sounds").apply { mkdirs() }

    suspend fun import(uri: Uri): ImportOutcome = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val rawName = queryDisplayName(resolver, uri) ?: uri.lastPathSegment ?: "sound"
        val extension = rawName.substringAfterLast('.', missingDelimiterValue = "")
        val format = SoundFormat.fromExtension(extension)
        val baseName = if (extension.isNotEmpty()) rawName.removeSuffix(".$extension") else rawName

        if (format == null) {
            return@withContext ImportOutcome.Unsupported(rawName)
        }

        val generatedFileName = "${UUID.randomUUID()}.${extension.lowercase()}"
        val destination = File(soundsDir, generatedFileName)

        try {
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destination).use { output ->
                    input.copyTo(output, bufferSize = COPY_BUFFER_BYTES)
                }
            } ?: return@withContext ImportOutcome.Unreadable(rawName, "File picker returned no data")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to copy $rawName", e)
            destination.delete()
            return@withContext ImportOutcome.Unreadable(rawName, e.message ?: "I/O error")
        }

        val durationMs = probeDurationMs(destination)
        if (durationMs == null) {
            // Copied fine but isn't actually decodable audio (e.g. renamed non-audio file).
            destination.delete()
            return@withContext ImportOutcome.Unsupported(rawName)
        }

        ImportOutcome.Success(
            displayName = baseName.ifBlank { "Sound" },
            generatedFileName = generatedFileName,
            format = format,
            durationMs = durationMs
        )
    }

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? {
        var cursor: Cursor? = null
        return try {
            cursor = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            if (cursor != null && cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) cursor.getString(index) else null
            } else null
        } catch (e: Exception) {
            Log.w(TAG, "Could not read display name for $uri", e)
            null
        } finally {
            cursor?.close()
        }
    }

    /** Returns null when the file cannot be opened as a decodable audio track at all. */
    private fun probeDurationMs(file: File): Long? {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(file.absolutePath)
            var longestUs = 0L
            for (i in 0 until extractor.trackCount) {
                val format: MediaFormat = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (!mime.startsWith("audio/")) continue
                val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                    format.getLong(MediaFormat.KEY_DURATION)
                } else 0L
                if (durationUs > longestUs) longestUs = durationUs
            }
            if (extractor.trackCount == 0) null else longestUs / 1000
        } catch (e: Exception) {
            Log.w(TAG, "File did not decode as audio: ${file.name}", e)
            null
        } finally {
            extractor.release()
        }
    }

    companion object {
        private const val TAG = "SoundFileImporter"
        private const val COPY_BUFFER_BYTES = 64 * 1024
    }
}
