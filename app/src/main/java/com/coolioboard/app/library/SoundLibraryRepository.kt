package com.coolioboard.app.library

import android.content.Context
import android.util.Log
import com.coolioboard.app.model.Sound
import com.coolioboard.app.model.SoundFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Owns the sound library's persisted state. Imported audio bytes live in
 * [soundsDir]; metadata (name, volume, format, dates) lives in a single
 * [libraryFile] JSON document. Both are app-private storage, so the library
 * survives app and device restarts without any permission beyond normal app
 * storage access.
 *
 * This class only knows about *storage*. File copying/validation lives in
 * [SoundFileImporter]; audio playback lives in the `playback` package.
 */
class SoundLibraryRepository(context: Context) {

    private val appContext = context.applicationContext
    private val soundsDir: File = File(appContext.filesDir, "sounds").apply { mkdirs() }
    private val libraryFile: File = File(appContext.filesDir, "library.json")

    private val _sounds = MutableStateFlow<List<Sound>>(emptyList())
    val sounds: StateFlow<List<Sound>> = _sounds

    suspend fun load() = withContext(Dispatchers.IO) {
        _sounds.value = readLibraryFile()
    }

    fun fileFor(sound: Sound): File = File(soundsDir, sound.fileName)

    fun directoryForNewFile(generatedFileName: String): File = File(soundsDir, generatedFileName)

    suspend fun addSound(
        displayName: String,
        generatedFileName: String,
        format: SoundFormat,
        durationMs: Long
    ): Sound = withContext(Dispatchers.IO) {
        val uniqueName = uniqueDisplayName(displayName, _sounds.value)
        val sound = Sound(
            id = UUID.randomUUID().toString(),
            name = uniqueName,
            fileName = generatedFileName,
            format = format,
            durationMs = durationMs
        )
        _sounds.update { it + sound }
        persist()
        sound
    }

    suspend fun rename(soundId: String, newName: String): Boolean = withContext(Dispatchers.IO) {
        val current = _sounds.value
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return@withContext false
        val duplicate = current.any { it.id != soundId && it.name.equals(trimmed, ignoreCase = true) }
        if (duplicate) return@withContext false
        _sounds.update { list -> list.map { if (it.id == soundId) it.copy(name = trimmed) else it } }
        persist()
        true
    }

    suspend fun updateVolume(soundId: String, volumePercent: Int) = withContext(Dispatchers.IO) {
        _sounds.update { list ->
            list.map { if (it.id == soundId) it.copy(volumePercent = volumePercent.coerceIn(0, 100)) else it }
        }
        persist()
    }

    suspend fun delete(soundId: String) = withContext(Dispatchers.IO) {
        val target = _sounds.value.firstOrNull { it.id == soundId }
        _sounds.update { list -> list.filterNot { it.id == soundId } }
        persist()
        target?.let { fileFor(it).delete() }
        Unit
    }

    fun isNameTaken(name: String, excludingId: String? = null): Boolean =
        _sounds.value.any { it.id != excludingId && it.name.equals(name.trim(), ignoreCase = true) }

    private fun uniqueDisplayName(requested: String, existing: List<Sound>): String {
        var candidate = requested.trim().ifEmpty { "Sound" }
        var suffix = 2
        while (existing.any { it.name.equals(candidate, ignoreCase = true) }) {
            candidate = "${requested.trim()} ($suffix)"
            suffix++
        }
        return candidate
    }

    private fun persist() {
        try {
            val array = JSONArray()
            _sounds.value.forEach { sound ->
                array.put(
                    JSONObject().apply {
                        put("id", sound.id)
                        put("name", sound.name)
                        put("fileName", sound.fileName)
                        put("format", sound.format.name)
                        put("durationMs", sound.durationMs)
                        put("volumePercent", sound.volumePercent)
                        put("dateAddedMillis", sound.dateAddedMillis)
                    }
                )
            }
            val root = JSONObject().apply {
                put("schemaVersion", 1)
                put("sounds", array)
            }
            libraryFile.writeText(root.toString())
        } catch (e: Exception) {
            Log.e(TAG, "Failed to persist library.json", e)
        }
    }

    private fun readLibraryFile(): List<Sound> {
        if (!libraryFile.exists()) return emptyList()
        return try {
            val root = JSONObject(libraryFile.readText())
            val array = root.optJSONArray("sounds") ?: return emptyList()
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val format = SoundFormat.fromExtension(obj.optString("format", "")) ?: run {
                        // Older/foreign entries store the enum name directly; fall back to that.
                        runCatching { SoundFormat.valueOf(obj.optString("format")) }.getOrNull()
                    } ?: continue
                    val fileName = obj.optString("fileName")
                    if (fileName.isEmpty() || !File(soundsDir, fileName).exists()) {
                        Log.w(TAG, "Skipping library entry with missing audio file: $fileName")
                        continue
                    }
                    add(
                        Sound(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            name = obj.optString("name", "Untitled"),
                            fileName = fileName,
                            format = format,
                            durationMs = obj.optLong("durationMs", 0L),
                            volumePercent = obj.optInt("volumePercent", 100),
                            dateAddedMillis = obj.optLong("dateAddedMillis", System.currentTimeMillis())
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read library.json; starting with an empty library", e)
            emptyList()
        }
    }

    companion object {
        private const val TAG = "SoundLibraryRepo"
    }
}
