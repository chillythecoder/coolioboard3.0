package com.coolioboard.app.settings

import android.content.Context
import android.content.SharedPreferences
import com.coolioboard.app.model.SortMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class AudioModePreference {
    LOCAL_ONLY,
    ROOT_EXPERIMENTAL
}

/**
 * All user-adjustable, persistent settings. Kept separate from the sound
 * library (which is about *content*) and from [com.coolioboard.app.root.RootManager]
 * (which is about *mechanism*) — this class only remembers what the user chose.
 */
class SettingsRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _audioModePreference = MutableStateFlow(readAudioModePreference())
    val audioModePreference: StateFlow<AudioModePreference> = _audioModePreference

    var masterVolumePercent: Int
        get() = prefs.getInt(KEY_MASTER_VOLUME, 100)
        set(value) = prefs.edit().putInt(KEY_MASTER_VOLUME, value.coerceIn(0, 100)).apply()

    var overlapEnabled: Boolean
        get() = prefs.getBoolean(KEY_OVERLAP, true)
        set(value) = prefs.edit().putBoolean(KEY_OVERLAP, value).apply()

    var sortMode: SortMode
        get() = runCatching { SortMode.valueOf(prefs.getString(KEY_SORT, null) ?: "") }
            .getOrDefault(SortMode.NAME_ASC)
        set(value) = prefs.edit().putString(KEY_SORT, value.name).apply()

    /** Has the user explicitly walked through the root-bridge consent dialog and enabled it? */
    var rootBridgeEnabled: Boolean
        get() = prefs.getBoolean(KEY_ROOT_BRIDGE_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_ROOT_BRIDGE_ENABLED, value).apply()

    fun setAudioModePreference(mode: AudioModePreference) {
        prefs.edit().putString(KEY_AUDIO_MODE, mode.name).apply()
        _audioModePreference.value = mode
    }

    /** Free-text label the user typed for the game they tested shared audio with. */
    val verifiedGameLabel: String?
        get() = prefs.getString(KEY_VERIFIED_GAME, null)

    val verifiedAtMillis: Long
        get() = prefs.getLong(KEY_VERIFIED_AT, 0L)

    fun storeVerification(gameLabel: String) {
        prefs.edit()
            .putString(KEY_VERIFIED_GAME, gameLabel)
            .putLong(KEY_VERIFIED_AT, System.currentTimeMillis())
            .apply()
    }

    fun clearVerification() {
        prefs.edit().remove(KEY_VERIFIED_GAME).remove(KEY_VERIFIED_AT).apply()
    }

    private fun readAudioModePreference(): AudioModePreference =
        runCatching { AudioModePreference.valueOf(prefs.getString(KEY_AUDIO_MODE, null) ?: "") }
            .getOrDefault(AudioModePreference.LOCAL_ONLY)

    companion object {
        private const val PREFS_NAME = "coolio_board_settings"
        private const val KEY_MASTER_VOLUME = "master_volume"
        private const val KEY_OVERLAP = "overlap_enabled"
        private const val KEY_SORT = "sort_mode"
        private const val KEY_AUDIO_MODE = "audio_mode_preference"
        private const val KEY_ROOT_BRIDGE_ENABLED = "root_bridge_enabled"
        private const val KEY_VERIFIED_GAME = "verified_game_label"
        private const val KEY_VERIFIED_AT = "verified_at_millis"
    }
}
