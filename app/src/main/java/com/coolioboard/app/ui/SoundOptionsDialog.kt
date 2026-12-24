package com.coolioboard.app.ui

import android.content.Context
import com.coolioboard.app.R
import com.coolioboard.app.databinding.DialogSoundOptionsBinding
import com.coolioboard.app.model.Sound
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class SoundOptionsDialog(
    private val context: Context,
    private val sound: Sound,
    private val onRenameRequested: (newName: String, onResult: (success: Boolean) -> Unit) -> Unit,
    private val onVolumeChanged: (percent: Int) -> Unit,
    private val onReplayRequested: () -> Unit,
    private val onDeleteConfirmed: () -> Unit
) {

    fun show() {
        val binding = DialogSoundOptionsBinding.inflate(android.view.LayoutInflater.from(context))
        binding.renameField.setText(sound.name)
        binding.volumeSlider.value = sound.volumePercent.toFloat()

        binding.volumeSlider.addOnChangeListener { _, value, fromUser ->
            if (fromUser) onVolumeChanged(value.toInt())
        }

        binding.btnReplay.setOnClickListener { onReplayRequested() }

        binding.btnDelete.setOnClickListener {
            MaterialAlertDialogBuilder(context)
                .setTitle(context.getString(R.string.options_delete_confirm_title, sound.name))
                .setMessage(R.string.options_delete_confirm_body)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete) { _, _ -> onDeleteConfirmed() }
                .show()
        }

        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle(context.getString(R.string.options_title, sound.name))
            .setView(binding.root)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_save, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val newName = binding.renameField.text?.toString().orEmpty()
                if (newName.isBlank()) {
                    binding.renameLayout.error = context.getString(R.string.rename_error_empty)
                    return@setOnClickListener
                }
                onRenameRequested(newName) { success ->
                    if (success) {
                        dialog.dismiss()
                    } else {
                        binding.renameLayout.error = context.getString(R.string.rename_error_duplicate)
                    }
                }
            }
        }

        dialog.show()
    }
}
