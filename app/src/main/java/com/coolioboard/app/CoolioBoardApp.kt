package com.coolioboard.app

import android.app.Application
import com.coolioboard.app.audio.SharedAudioManager
import com.coolioboard.app.audio.TestTonePlayer
import com.coolioboard.app.library.SoundFileImporter
import com.coolioboard.app.library.SoundLibraryRepository
import com.coolioboard.app.playback.PlaybackEngine
import com.coolioboard.app.root.RootManager
import com.coolioboard.app.settings.SettingsRepository

/**
 * Deliberately simple, hand-rolled composition root instead of a DI
 * framework: Coolio Board has few enough components that a dependency
 * injection library would add build complexity without adding clarity. Each
 * property below is one of the distinct components called for by the brief:
 * import, library storage, playback, shared-audio integration, and settings.
 */
class CoolioBoardApp : Application() {

    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var libraryRepository: SoundLibraryRepository
        private set
    lateinit var soundFileImporter: SoundFileImporter
        private set
    lateinit var rootManager: RootManager
        private set
    lateinit var sharedAudioManager: SharedAudioManager
        private set
    lateinit var playbackEngine: PlaybackEngine
        private set
    lateinit var testTonePlayer: TestTonePlayer
        private set

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        libraryRepository = SoundLibraryRepository(this)
        soundFileImporter = SoundFileImporter(this)
        rootManager = RootManager(this)
        sharedAudioManager = SharedAudioManager(this, rootManager, settingsRepository)
        playbackEngine = PlaybackEngine(sharedAudioManager).apply {
            overlapEnabled = settingsRepository.overlapEnabled
            masterVolumePercent = settingsRepository.masterVolumePercent
        }
        testTonePlayer = TestTonePlayer(sharedAudioManager)
    }
}
