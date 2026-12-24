package com.coolioboard.app.ui

import android.content.Context
import android.view.LayoutInflater
import android.widget.Toast
import com.coolioboard.app.R
import com.coolioboard.app.audio.AudioRouteState
import com.coolioboard.app.databinding.DialogSettingsBinding
import com.coolioboard.app.root.RootOperationResult
import com.coolioboard.app.settings.AudioModePreference
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SettingsDialog(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val app = context.app
    private val dateFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())

    fun show() {
        val binding = DialogSettingsBinding.inflate(LayoutInflater.from(context))
        val settings = app.settingsRepository

        binding.masterVolumeSlider.value = settings.masterVolumePercent.toFloat()
        binding.overlapSwitch.isChecked = settings.overlapEnabled
        binding.aboutVersion.text = context.getString(
            R.string.settings_about_version,
            packageVersionName()
        )

        when (settings.audioModePreference.value) {
            AudioModePreference.LOCAL_ONLY -> binding.radioLocalOnly.isChecked = true
            AudioModePreference.ROOT_EXPERIMENTAL -> binding.radioRootShared.isChecked = true
        }

        refreshRootSection(binding)

        binding.masterVolumeSlider.addOnChangeListener { _, value, fromUser ->
            if (!fromUser) return@addOnChangeListener
            val percent = value.toInt()
            settings.masterVolumePercent = percent
            app.playbackEngine.updateMasterVolume(percent)
        }

        binding.overlapSwitch.setOnCheckedChangeListener { _, checked ->
            settings.overlapEnabled = checked
            app.playbackEngine.overlapEnabled = checked
        }

        binding.audioModeGroup.setOnCheckedChangeListener { _, checkedId ->
            val mode = if (checkedId == binding.radioRootShared.id) {
                AudioModePreference.ROOT_EXPERIMENTAL
            } else {
                AudioModePreference.LOCAL_ONLY
            }
            settings.setAudioModePreference(mode)
            scope.launch {
                app.sharedAudioManager.refresh()
                refreshRootSection(binding)
            }
        }

        binding.btnRootLearnMore.setOnClickListener {
            MaterialAlertDialogBuilder(context)
                .setTitle(R.string.root_dialog_title)
                .setMessage(context.getString(R.string.root_dialog_body, app.packageName))
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }

        binding.btnRootToggle.setOnClickListener {
            if (settings.rootBridgeEnabled) {
                scope.launch {
                    app.sharedAudioManager.disableRootBridge()
                    Toast.makeText(context, R.string.root_disabled_toast, Toast.LENGTH_LONG).show()
                    refreshRootSection(binding)
                }
            } else {
                showEnableConsentDialog(binding)
            }
        }

        binding.btnRunSharedAudioTest.setOnClickListener {
            SharedAudioTestDialog(context, scope).show()
        }

        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.settings_title)
            .setView(binding.root)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun showEnableConsentDialog(binding: DialogSettingsBinding) {
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.root_dialog_title)
            .setMessage(context.getString(R.string.root_dialog_body, app.packageName))
            .setNegativeButton(R.string.root_dialog_deny, null)
            .setPositiveButton(R.string.root_dialog_allow) { _, _ ->
                scope.launch {
                    when (val result = app.sharedAudioManager.enableRootBridge()) {
                        is RootOperationResult.Granted -> refreshRootSection(binding)
                        is RootOperationResult.Refused -> {
                            MaterialAlertDialogBuilder(context)
                                .setTitle(R.string.root_grant_failed_title)
                                .setMessage(
                                    context.getString(R.string.root_grant_failed_body) +
                                        "\n\n" + result.reason
                                )
                                .setPositiveButton(android.R.string.ok, null)
                                .show()
                            refreshRootSection(binding)
                        }
                        RootOperationResult.NotAvailable -> {
                            MaterialAlertDialogBuilder(context)
                                .setTitle(R.string.root_not_found_title)
                                .setMessage(R.string.root_not_found_body)
                                .setPositiveButton(android.R.string.ok, null)
                                .show()
                        }
                        is RootOperationResult.Error -> {
                            Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
            .show()
    }

    private fun refreshRootSection(binding: DialogSettingsBinding) {
        val settings = app.settingsRepository
        binding.rootStatusText.text = context.getString(
            if (settings.rootBridgeEnabled) R.string.settings_root_status_on else R.string.settings_root_status_off
        )
        binding.btnRootToggle.text = context.getString(
            if (settings.rootBridgeEnabled) R.string.settings_root_disable else R.string.settings_root_enable
        )
        binding.btnRootToggle.isEnabled =
            settings.audioModePreference.value == AudioModePreference.ROOT_EXPERIMENTAL

        scope.launch {
            val rootAvailable = app.rootManager.isRootAvailable()
            binding.audioModeDetail.text = context.getString(
                if (rootAvailable) {
                    R.string.settings_audio_mode_root_detail_available
                } else {
                    R.string.settings_audio_mode_root_detail_unavailable
                }
            )
        }

        when (val state = app.sharedAudioManager.state.value) {
            is AudioRouteState.Verified -> {
                binding.btnRunSharedAudioTest.visibility = android.view.View.VISIBLE
                binding.verificationStatusText.visibility = android.view.View.VISIBLE
                binding.verificationStatusText.text = context.getString(
                    R.string.verification_status_format,
                    state.gameLabel,
                    dateFormat.format(Date(state.verifiedAtMillis))
                )
            }
            AudioRouteState.AwaitingVerification -> {
                binding.btnRunSharedAudioTest.visibility = android.view.View.VISIBLE
                binding.verificationStatusText.visibility = android.view.View.GONE
            }
            is AudioRouteState.LocalOnly -> {
                binding.btnRunSharedAudioTest.visibility = android.view.View.GONE
                binding.verificationStatusText.visibility = android.view.View.GONE
            }
        }
    }

    private fun packageVersionName(): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
    } catch (e: Exception) {
        "unknown"
    }
}
