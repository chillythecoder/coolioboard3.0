package com.coolioboard.app.audio

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import com.coolioboard.app.root.RootManager
import com.coolioboard.app.root.RootOperationResult
import com.coolioboard.app.settings.AudioModePreference
import com.coolioboard.app.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The single source of truth for "what will happen to a sound when it's
 * played right now". Nothing else in the app is allowed to claim shared
 * playback is active — everyone else reads [state].
 *
 * On stock, non-rooted Horizon OS there is no supported way for a normal
 * sideloaded app to inject audio into another app's outgoing microphone
 * stream: `CAPTURE_AUDIO_OUTPUT` and `MODIFY_AUDIO_ROUTING` are
 * signature|privileged permissions that only platform/system apps can hold,
 * and nothing in the public Android or Horizon OS SDK exposes an
 * app-installable virtual microphone. That is a platform restriction, not a
 * missing feature in this app, so [LocalOnlyReason.NO_REMOTE_SUBMIX_ON_THIS_DEVICE]
 * / [LocalOnlyReason.PERMISSION_REFUSED_BY_PLATFORM] are expected outcomes on
 * most headsets even when root is present. See /docs/SHARED_AUDIO.md.
 */
class SharedAudioManager(
    context: Context,
    private val rootManager: RootManager,
    private val settings: SettingsRepository
) {
    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val appContext = context.applicationContext

    private val _state = MutableStateFlow<AudioRouteState>(AudioRouteState.LocalOnly(LocalOnlyReason.USER_SELECTED))
    val state: StateFlow<AudioRouteState> = _state

    suspend fun refresh() {
        _state.value = computeState()
    }

    private suspend fun computeState(): AudioRouteState {
        if (settings.audioModePreference.value != AudioModePreference.ROOT_EXPERIMENTAL) {
            return AudioRouteState.LocalOnly(LocalOnlyReason.USER_SELECTED)
        }
        if (!settings.rootBridgeEnabled) {
            return AudioRouteState.LocalOnly(LocalOnlyReason.USER_SELECTED)
        }
        if (!rootManager.isRootAvailable()) {
            return AudioRouteState.LocalOnly(LocalOnlyReason.NO_ROOT)
        }
        val permissionGranted = appContext.checkSelfPermission(RootManager.CAPTURE_AUDIO_OUTPUT_PERMISSION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!permissionGranted) {
            return AudioRouteState.LocalOnly(LocalOnlyReason.PERMISSION_REFUSED_BY_PLATFORM)
        }
        if (!hasRemoteSubmixPath()) {
            return AudioRouteState.LocalOnly(LocalOnlyReason.NO_REMOTE_SUBMIX_ON_THIS_DEVICE)
        }
        val label = settings.verifiedGameLabel
        return if (label != null) {
            AudioRouteState.Verified(label, settings.verifiedAtMillis)
        } else {
            AudioRouteState.AwaitingVerification
        }
    }

    /** True only if this device's audio HAL advertises a remote-submix input *and* output. */
    fun hasRemoteSubmixPath(): Boolean {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val inputs = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
        return outputs.any { it.type == AudioDeviceInfo.TYPE_REMOTE_SUBMIX } &&
            inputs.any { it.type == AudioDeviceInfo.TYPE_REMOTE_SUBMIX }
    }

    /** The remote-submix output device sounds should be routed to while the bridge is wired up. */
    fun preferredPlaybackDevice(): AudioDeviceInfo? {
        if (_state.value is AudioRouteState.LocalOnly) return null
        return audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .firstOrNull { it.type == AudioDeviceInfo.TYPE_REMOTE_SUBMIX }
    }

    suspend fun enableRootBridge(): RootOperationResult {
        val result = rootManager.enableAudioBridge()
        if (result is RootOperationResult.Granted) {
            settings.rootBridgeEnabled = true
        }
        refresh()
        return result
    }

    suspend fun disableRootBridge() {
        rootManager.disableAndUndo()
        settings.rootBridgeEnabled = false
        settings.clearVerification()
        refresh()
    }

    suspend fun markVerifiedWithSecondPlayer(gameLabel: String) {
        settings.storeVerification(gameLabel.trim().ifEmpty { "Unnamed game" })
        refresh()
    }

    suspend fun markSecondPlayerDidNotHearIt() {
        settings.clearVerification()
        refresh()
    }
}
