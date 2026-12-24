package com.coolioboard.app.model

/**
 * One imported sound button.
 *
 * [fileName] is the private, app-generated file name under `filesDir/sounds/`.
 * It is intentionally decoupled from the user-visible [name] so renaming a
 * sound never has to touch the file on disk.
 */
data class Sound(
    val id: String,
    val name: String,
    val fileName: String,
    val format: SoundFormat,
    val durationMs: Long,
    val volumePercent: Int = 100,
    val dateAddedMillis: Long = System.currentTimeMillis()
)

enum class SoundFormat {
    MP3,
    WAV;

    companion object {
        fun fromExtension(extension: String): SoundFormat? = when (extension.lowercase()) {
            "mp3" -> MP3
            "wav" -> WAV
            else -> null
        }
    }
}

enum class SortMode {
    NAME_ASC,
    NAME_DESC,
    NEWEST_FIRST,
    OLDEST_FIRST
}
