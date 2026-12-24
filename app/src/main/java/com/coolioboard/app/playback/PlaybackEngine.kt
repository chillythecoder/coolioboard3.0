package com.coolioboard.app.playback

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import com.coolioboard.app.audio.AudioRouteState
import com.coolioboard.app.audio.SharedAudioManager
import com.coolioboard.app.model.Sound
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.io.File

sealed interface PlaybackEvent {
    data class Error(val sound: Sound, val message: String) : PlaybackEvent
}

private class ActivePlayback(val player: MediaPlayer, var soundVolumePercent: Int)

/**
 * Owns every [MediaPlayer] currently alive for the sound library. Does not
 * know about file import or the on-disk library format -- only how to make a
 * given [Sound]'s audio file play, stop, and report its own state.
 *
 * Routing rule that keeps the two playback paths from ever running at once
 * (this is what satisfies "avoid sending the same sound twice or creating
 * feedback"): when [SharedAudioManager.state] is anything other than
 * [AudioRouteState.LocalOnly], playback is routed *exclusively* to the
 * remote-submix device instead of the headset speakers. Nothing is ever
 * played to both destinations for the same press.
 */
class PlaybackEngine(private val sharedAudioManager: SharedAudioManager) {

    private val players = mutableMapOf<String, ActivePlayback>()

    private val _playingIds = MutableStateFlow<Set<String>>(emptySet())
    val playingIds: StateFlow<Set<String>> = _playingIds

    private val _events = MutableSharedFlow<PlaybackEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<PlaybackEvent> = _events

    var overlapEnabled: Boolean = true
    var masterVolumePercent: Int = 100

    fun play(sound: Sound, file: File) {
        if (!file.exists()) {
            emitError(sound, "The audio file for this sound is missing from storage.")
            return
        }

        if (!overlapEnabled) {
            stopAllExcept(sound.id)
        } else {
            // Replaying the same sound always restarts it from the beginning
            // rather than letting two copies of itself stack up.
            stop(sound.id)
        }

        val activePlayback = ActivePlayback(MediaPlayer(), sound.volumePercent)
        try {
            activePlayback.player.apply {
                setAudioAttributes(audioAttributes())
                setDataSource(file.absolutePath)
                setOnPreparedListener { mp ->
                    applyVolume(mp, activePlayback.soundVolumePercent)
                    routeIfSharing(mp)
                    mp.start()
                }
                setOnCompletionListener { onSoundFinished(sound.id) }
                setOnErrorListener { _, what, extra ->
                    emitError(sound, "Playback error (what=$what, extra=$extra)")
                    onSoundFinished(sound.id)
                    true
                }
                prepareAsync()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start playback for ${sound.name}", e)
            emitError(sound, e.message ?: "Could not start playback")
            return
        }

        players[sound.id] = activePlayback
        _playingIds.update { it + sound.id }
    }

    fun stop(soundId: String) {
        players.remove(soundId)?.let { releaseQuietly(it.player) }
        _playingIds.update { it - soundId }
    }

    fun stopAll() {
        players.values.forEach { releaseQuietly(it.player) }
        players.clear()
        _playingIds.update { emptySet() }
    }

    /** Applied immediately to anything currently playing; future plays read it fresh from Settings. */
    fun updateMasterVolume(percent: Int) {
        masterVolumePercent = percent
        players.values.forEach { applyVolume(it.player, it.soundVolumePercent) }
    }

    /** Live-updates one sound's volume while it happens to be playing right now. */
    fun updateSoundVolumeIfPlaying(soundId: String, percent: Int) {
        players[soundId]?.let {
            it.soundVolumePercent = percent
            applyVolume(it.player, percent)
        }
    }

    private fun stopAllExcept(soundId: String) {
        val toStop = players.keys.filterNot { it == soundId }
        toStop.forEach { stop(it) }
    }

    fun isPlaying(soundId: String): Boolean = players.containsKey(soundId)

    private fun onSoundFinished(soundId: String) {
        players.remove(soundId)?.let { releaseQuietly(it.player) }
        _playingIds.update { it - soundId }
    }

    private fun applyVolume(player: MediaPlayer, soundVolumePercent: Int) {
        val combined = (soundVolumePercent / 100f) * (masterVolumePercent / 100f)
        try {
            player.setVolume(combined, combined)
        } catch (_: IllegalStateException) {
            // Player already released between the volume change and this call; ignore.
        }
    }

    private fun routeIfSharing(player: MediaPlayer) {
        val device = sharedAudioManager.preferredPlaybackDevice()
        if (device != null) {
            player.setPreferredDevice(device)
        }
    }

    private fun audioAttributes(): AudioAttributes {
        // USAGE_GAME + no audio-focus request: playback never pauses other
        // apps' audio and never touches the microphone/record path, so the
        // headset mic keeps working for real speech while a sound plays.
        return AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }

    private fun emitError(sound: Sound, message: String) {
        _events.tryEmit(PlaybackEvent.Error(sound, message))
    }

    private fun releaseQuietly(player: MediaPlayer) {
        try {
            if (player.isPlaying) player.stop()
        } catch (_: IllegalStateException) {
            // Already stopped/released; nothing to do.
        } finally {
            player.release()
        }
    }

    companion object {
        private const val TAG = "PlaybackEngine"
    }
}
