package com.coolioboard.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin

/**
 * Plays a short synthesized tone through whatever device
 * [SharedAudioManager.preferredPlaybackDevice] currently points to, so the
 * two-player verification test in Settings exercises the exact same audio
 * path real sounds use — without needing a bundled audio asset.
 */
class TestTonePlayer(private val sharedAudioManager: SharedAudioManager) {

    fun play() {
        val sampleRate = 44100
        val durationSeconds = 0.6
        val frameCount = (sampleRate * durationSeconds).toInt()
        val samples = ShortArray(frameCount)
        for (i in 0 until frameCount) {
            // A gentle two-tone chirp (440 Hz then 660 Hz) is easier for a
            // second player to notice and describe than a flat beep.
            val freq = if (i < frameCount / 2) 440.0 else 660.0
            val t = i / sampleRate.toDouble()
            val envelope = 1.0 - kotlin.math.abs((i - frameCount / 2.0) / (frameCount / 2.0))
            samples[i] = (sin(2.0 * PI * freq * t) * Short.MAX_VALUE * 0.6 * envelope).toInt().toShort()
        }

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(samples.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        sharedAudioManager.preferredPlaybackDevice()?.let { device ->
            track.setPreferredDevice(device)
        }

        track.write(samples, 0, samples.size)
        track.setNotificationMarkerPosition(frameCount)
        track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
            override fun onMarkerReached(t: AudioTrack?) {
                t?.release()
            }
            override fun onPeriodicNotification(t: AudioTrack?) = Unit
        })
        track.play()
    }
}
