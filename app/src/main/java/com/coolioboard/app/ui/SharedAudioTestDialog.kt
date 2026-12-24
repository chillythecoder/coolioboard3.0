package com.coolioboard.app.ui

import android.content.Context
import android.view.LayoutInflater
import android.widget.Toast
import com.coolioboard.app.R
import com.coolioboard.app.databinding.DialogSharedAudioTestBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Guides the one thing this app cannot verify on its own: whether a second
 * person in the same voice chat actually heard a sound. The app only
 * switches its status chip to "Shared voice chat" after a human answers this
 * honestly — see [com.coolioboard.app.audio.SharedAudioManager.markVerifiedWithSecondPlayer].
 */
class SharedAudioTestDialog(
    private val context: Context,
    private val scope: CoroutineScope
) {
    fun show() {
        val app = context.app
        val binding = DialogSharedAudioTestBinding.inflate(LayoutInflater.from(context))
        binding.gameNameField.setText(app.settingsRepository.verifiedGameLabel.orEmpty())

        binding.btnPlayTestSound.setOnClickListener { app.testTonePlayer.play() }

        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle(R.string.test_dialog_title)
            .setView(binding.root)
            .setNegativeButton(R.string.action_cancel, null)
            .create()

        binding.btnTheyHeardIt.setOnClickListener {
            val gameName = binding.gameNameField.text?.toString().orEmpty()
            if (gameName.isBlank()) {
                binding.gameNameLayout.error = context.getString(R.string.test_game_name_required)
                return@setOnClickListener
            }
            scope.launch { app.sharedAudioManager.markVerifiedWithSecondPlayer(gameName) }
            dialog.dismiss()
        }

        binding.btnTheyDidNotHearIt.setOnClickListener {
            scope.launch { app.sharedAudioManager.markSecondPlayerDidNotHearIt() }
            Toast.makeText(context, R.string.test_not_heard_toast, Toast.LENGTH_LONG).show()
            dialog.dismiss()
        }

        dialog.show()
        app.testTonePlayer.play()
    }
}
