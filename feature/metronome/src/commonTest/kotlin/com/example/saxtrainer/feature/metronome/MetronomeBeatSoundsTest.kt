package com.example.saxtrainer.feature.metronome

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.saxtrainer.core.audio.metronome.BeatSound
import com.example.saxtrainer.core.audio.metronome.BeatSound.ACCENT
import com.example.saxtrainer.core.audio.metronome.BeatSound.NORMAL
import com.example.saxtrainer.core.audio.metronome.BeatSound.SILENT
import com.example.saxtrainer.core.audio.metronome.Metronome
import com.example.saxtrainer.core.audio.metronome.MetronomeEngineState
import com.example.saxtrainer.core.music.TimeSignature
import com.example.saxtrainer.core.settings.Exercise
import com.example.saxtrainer.core.settings.InMemoryExerciseSetupRepository
import com.example.saxtrainer.core.settings.exerciseSetup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Each beat's sound and the half-beat choices, as set on the practice screen. */
@OptIn(ExperimentalCoroutinesApi::class)
class MetronomeBeatSoundsTest {

    private val store = ViewModelStore()
    private val setups = InMemoryExerciseSetupRepository()
    private val engine = RecordingMetronome()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        screenScope.cancel()
        store.clear()
        Dispatchers.resetMain()
    }

    // The screen's state only follows the engine while something collects it, as the screen does.
    private val screenScope = CoroutineScope(UnconfinedTestDispatcher())

    private fun openScreen(): MetronomeViewModel = ViewModelProvider.create(
        store,
        viewModelFactory {
            initializer { MetronomeViewModel(engine = engine, exerciseSetups = setups) }
        },
    )[MetronomeViewModel::class].also { viewModel ->
        screenScope.launch { viewModel.uiState.collect { } }
    }

    @Test
    fun `a bar opens with beat one accented and the rest normal`() {
        val viewModel = openScreen()

        assertEquals(listOf(ACCENT, NORMAL, NORMAL, NORMAL), viewModel.uiState.value.beatSounds)
        assertEquals(listOf(ACCENT, NORMAL, NORMAL, NORMAL), engine.beatSounds)
    }

    @Test
    fun `tapping a beat cycles it through accent and silent back to normal`() {
        val viewModel = openScreen()

        viewModel.cycleBeatSound(1)
        assertEquals(ACCENT, viewModel.uiState.value.beatSounds[1])
        viewModel.cycleBeatSound(1)
        assertEquals(SILENT, viewModel.uiState.value.beatSounds[1])
        assertEquals(SILENT, engine.beatSounds[1])
        viewModel.cycleBeatSound(1)
        assertEquals(NORMAL, viewModel.uiState.value.beatSounds[1])
    }

    @Test
    fun `a longer bar keeps the beats both bars share`() {
        val viewModel = openScreen()
        viewModel.cycleBeatSound(2)
        viewModel.cycleBeatSound(2)

        viewModel.setTimeSignature(TimeSignature(5, 4))

        val expected = listOf(ACCENT, NORMAL, SILENT, NORMAL, NORMAL)
        assertEquals(expected, viewModel.uiState.value.beatSounds)
        assertEquals(expected, engine.beatSounds)
    }

    @Test
    fun `the beat sounds are there again the next time the metronome opens`() {
        openScreen().cycleBeatSound(3)
        store.clear()

        assertEquals(listOf(ACCENT, NORMAL, NORMAL, ACCENT), openScreen().uiState.value.beatSounds)
    }

    @Test
    fun `a setup from before beats could be set keeps its first-beat choice`() {
        setups.remember(Exercise.METRONOME, exerciseSetup { put("accent_first_beat", false) })

        assertEquals(listOf(NORMAL, NORMAL, NORMAL, NORMAL), openScreen().uiState.value.beatSounds)
    }

    @Test
    fun `hiding the half-beat markers silences the half-beat click until they show again`() {
        val viewModel = openScreen()
        assertTrue(engine.halfBeatSound)

        viewModel.setVisualizeHalfBeats(false)
        assertFalse(engine.halfBeatSound)
        assertTrue(viewModel.uiState.value.halfBeatSound, "the choice itself is kept")

        viewModel.setVisualizeHalfBeats(true)
        assertTrue(engine.halfBeatSound)
    }

    @Test
    fun `a half-beat click turned off stays off when the markers come back`() {
        val viewModel = openScreen()
        viewModel.setHalfBeatSound(false)
        viewModel.setVisualizeHalfBeats(false)
        viewModel.setVisualizeHalfBeats(true)

        assertFalse(engine.halfBeatSound)
        store.clear()

        assertFalse(openScreen().uiState.value.halfBeatSound)
        assertFalse(engine.halfBeatSound)
    }

    /** Keeps what it was told about sounds, which is all these tests need to see. */
    private class RecordingMetronome : Metronome {
        private val _state = MutableStateFlow(MetronomeEngineState())
        override val state: StateFlow<MetronomeEngineState> = _state

        var beatSounds: List<BeatSound> = emptyList()
            private set
        var halfBeatSound = true
            private set

        override fun setBpm(bpm: Int) {
            _state.value = _state.value.copy(bpm = bpm)
        }

        override fun setTimeSignature(signature: TimeSignature) {
            _state.value = _state.value.copy(beatsPerBar = signature.beatsPerBar)
        }

        override fun setBeatSounds(sounds: List<BeatSound>) {
            beatSounds = sounds
        }

        override fun setHalfBeatSound(enabled: Boolean) {
            halfBeatSound = enabled
        }

        override fun start() {
            _state.value = _state.value.copy(isRunning = true)
        }

        override fun stop() {
            _state.value = _state.value.copy(isRunning = false)
        }

        override fun release() = stop()
    }
}
