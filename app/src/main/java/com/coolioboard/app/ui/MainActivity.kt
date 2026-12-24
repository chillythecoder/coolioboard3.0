package com.coolioboard.app.ui

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.widget.PopupMenu
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.addTextChangedListener
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import com.coolioboard.app.R
import com.coolioboard.app.audio.AudioRouteState
import com.coolioboard.app.audio.LocalOnlyReason
import com.coolioboard.app.databinding.ActivityMainBinding
import com.coolioboard.app.library.ImportOutcome
import com.coolioboard.app.model.Sound
import com.coolioboard.app.model.SortMode
import com.coolioboard.app.playback.PlaybackEvent
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var adapter: SoundAdapter

    private var allSounds: List<Sound> = emptyList()
    private var searchQuery: String = ""

    private val importLauncher =
        registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isNotEmpty()) importSounds(uris)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupGrid()
        setupTopBar()
        setupSearchAndSort()
        observeState()

        lifecycleScope.launch {
            app.libraryRepository.load()
            app.sharedAudioManager.refresh()
        }
    }

    private fun setupGrid() {
        adapter = SoundAdapter(
            onPlay = { sound -> playSound(sound) },
            onOptions = { sound -> showSoundOptions(sound) }
        )
        val spanCount = (resources.displayMetrics.widthPixels / dp(176)).coerceAtLeast(2)
        binding.soundGrid.layoutManager = GridLayoutManager(this, spanCount)
        binding.soundGrid.adapter = adapter
    }

    private fun setupTopBar() {
        binding.btnImport.setOnClickListener {
            importLauncher.launch(arrayOf("audio/*"))
        }
        binding.btnStopAll.setOnClickListener {
            app.playbackEngine.stopAll()
        }
        binding.btnSettings.setOnClickListener {
            SettingsDialog(this, lifecycleScope).show()
        }
        binding.statusChip.setOnClickListener {
            SettingsDialog(this, lifecycleScope).show()
        }
    }

    private fun setupSearchAndSort() {
        binding.searchField.addTextChangedListener { text ->
            searchQuery = text?.toString().orEmpty()
            binding.btnClearSearch.visibility = if (searchQuery.isEmpty()) View.GONE else View.VISIBLE
            refreshGrid()
        }
        binding.btnClearSearch.setOnClickListener {
            binding.searchField.setText("")
        }
        updateSortButtonLabel(app.settingsRepository.sortMode)
        binding.btnSort.setOnClickListener { showSortMenu() }
    }

    private fun showSortMenu() {
        val popup = PopupMenu(this, binding.btnSort)
        popup.menuInflater.inflate(R.menu.menu_sort, popup.menu)
        popup.setOnMenuItemClickListener { item ->
            val mode = when (item.itemId) {
                R.id.sort_name_az -> SortMode.NAME_ASC
                R.id.sort_name_za -> SortMode.NAME_DESC
                R.id.sort_newest -> SortMode.NEWEST_FIRST
                R.id.sort_oldest -> SortMode.OLDEST_FIRST
                else -> SortMode.NAME_ASC
            }
            app.settingsRepository.sortMode = mode
            updateSortButtonLabel(mode)
            refreshGrid()
            true
        }
        popup.show()
    }

    private fun updateSortButtonLabel(mode: SortMode) {
        binding.btnSort.text = getString(
            when (mode) {
                SortMode.NAME_ASC -> R.string.sort_name_az
                SortMode.NAME_DESC -> R.string.sort_name_za
                SortMode.NEWEST_FIRST -> R.string.sort_newest
                SortMode.OLDEST_FIRST -> R.string.sort_oldest
            }
        )
    }

    private fun observeState() {
        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    app.libraryRepository.sounds.collect { sounds ->
                        allSounds = sounds
                        refreshGrid()
                    }
                }
                launch {
                    app.playbackEngine.playingIds.collect { ids ->
                        adapter.setPlayingIds(ids)
                    }
                }
                launch {
                    app.sharedAudioManager.state.collect { state ->
                        updateStatusChip(state)
                    }
                }
                launch {
                    app.playbackEngine.events.collect { event ->
                        when (event) {
                            is PlaybackEvent.Error ->
                                Toast.makeText(
                                    this@MainActivity,
                                    "${event.sound.name}: ${event.message}",
                                    Toast.LENGTH_LONG
                                ).show()
                        }
                    }
                }
            }
        }
    }

    private fun refreshGrid() {
        val filtered = allSounds.filter { it.name.contains(searchQuery, ignoreCase = true) }
        val sorted = sortSounds(filtered, app.settingsRepository.sortMode)
        adapter.submitList(sorted)
        adapter.setPlayingIds(app.playbackEngine.playingIds.value)

        val showEmpty = sorted.isEmpty()
        binding.emptyState.visibility = if (showEmpty) View.VISIBLE else View.GONE
        binding.soundGrid.visibility = if (showEmpty) View.GONE else View.VISIBLE
        if (showEmpty) {
            if (allSounds.isEmpty()) {
                binding.emptyTitle.setText(R.string.empty_library_title)
                binding.emptyBody.setText(R.string.empty_library_body)
            } else {
                binding.emptyTitle.setText(R.string.empty_search_title)
                binding.emptyBody.setText(R.string.empty_search_body)
            }
        }
    }

    private fun sortSounds(sounds: List<Sound>, mode: SortMode): List<Sound> = when (mode) {
        SortMode.NAME_ASC -> sounds.sortedBy { it.name.lowercase() }
        SortMode.NAME_DESC -> sounds.sortedByDescending { it.name.lowercase() }
        SortMode.NEWEST_FIRST -> sounds.sortedByDescending { it.dateAddedMillis }
        SortMode.OLDEST_FIRST -> sounds.sortedBy { it.dateAddedMillis }
    }

    private fun playSound(sound: Sound) {
        val file = app.libraryRepository.fileFor(sound)
        app.playbackEngine.play(sound, file)
    }

    private fun showSoundOptions(sound: Sound) {
        SoundOptionsDialog(
            context = this,
            sound = sound,
            onRenameRequested = { newName, onResult ->
                lifecycleScope.launch {
                    val success = app.libraryRepository.rename(sound.id, newName)
                    onResult(success)
                }
            },
            onVolumeChanged = { percent ->
                lifecycleScope.launch { app.libraryRepository.updateVolume(sound.id, percent) }
                app.playbackEngine.updateSoundVolumeIfPlaying(sound.id, percent)
            },
            onReplayRequested = { playSound(sound) },
            onDeleteConfirmed = {
                app.playbackEngine.stop(sound.id)
                lifecycleScope.launch { app.libraryRepository.delete(sound.id) }
            }
        ).show()
    }

    private fun importSounds(uris: List<android.net.Uri>) {
        lifecycleScope.launch {
            val importedNames = mutableListOf<String>()
            uris.forEach { uri ->
                when (val outcome = app.soundFileImporter.import(uri)) {
                    is ImportOutcome.Success -> {
                        val sound = app.libraryRepository.addSound(
                            displayName = outcome.displayName,
                            generatedFileName = outcome.generatedFileName,
                            format = outcome.format,
                            durationMs = outcome.durationMs
                        )
                        importedNames += sound.name
                    }
                    is ImportOutcome.Unsupported -> Toast.makeText(
                        this@MainActivity,
                        getString(R.string.import_error_unsupported, outcome.originalLabel),
                        Toast.LENGTH_LONG
                    ).show()
                    is ImportOutcome.Unreadable -> Toast.makeText(
                        this@MainActivity,
                        getString(R.string.import_error_unreadable, outcome.originalLabel),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            when (importedNames.size) {
                0 -> Unit
                1 -> Toast.makeText(
                    this@MainActivity,
                    getString(R.string.import_done_one, importedNames.first()),
                    Toast.LENGTH_SHORT
                ).show()
                else -> Toast.makeText(
                    this@MainActivity,
                    getString(R.string.import_done_many, importedNames.size),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun updateStatusChip(state: AudioRouteState) {
        val (colorRes, textRes) = when (state) {
            is AudioRouteState.LocalOnly -> when (state.reason) {
                LocalOnlyReason.USER_SELECTED -> R.color.status_local to R.string.status_local_only
                else -> R.color.status_blocked to R.string.status_shared_blocked
            }
            AudioRouteState.AwaitingVerification -> R.color.status_blocked to R.string.status_awaiting_verification
            is AudioRouteState.Verified -> R.color.status_shared to R.string.status_shared_voice_chat
        }
        binding.statusDot.backgroundTintList = ColorStateList.valueOf(getColor(colorRes))
        binding.statusText.setText(textRes)
        binding.statusChip.contentDescription = getString(textRes)
    }
}
