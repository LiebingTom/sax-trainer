package com.example.saxtrainer.feature.metronome

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.saxtrainer.core.audio.metronome.ActiveMetronome
import com.example.saxtrainer.core.audio.metronome.BeatSound
import com.example.saxtrainer.core.audio.metronome.Metronome
import com.example.saxtrainer.core.exercise.monotonicNanos
import com.example.saxtrainer.core.audio.metronome.MetronomeEngineState
import com.example.saxtrainer.core.audio.metronome.MetronomeError
import com.example.saxtrainer.core.settings.Exercise
import com.example.saxtrainer.core.settings.ExerciseSetupRepository
import com.example.saxtrainer.core.settings.InMemoryExerciseSetupRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import com.example.saxtrainer.core.music.Tempo
import com.example.saxtrainer.core.music.TimeSignature

/** Everything the metronome screen renders. */
data class MetronomeUiState(
    val bpm: Int = Metronome.DEFAULT_BPM,
    val isRunning: Boolean = false,
    val beatsPerBar: Int = TimeSignature.FOUR_FOUR.beatsPerBar,
    val currentBeat: Int = 0,
    /** How each beat of the bar sounds, beat one first; one entry per beat. */
    val beatSounds: List<BeatSound> = beatSoundsFor(emptyList(), beatsPerBar),
    /** Whether the midpoint after [currentBeat] has just been heard. */
    val halfBeatActive: Boolean = false,
    val beatCounter: Long = 0,
    val error: MetronomeError? = null,
    /** Whether the midpoint between beats gets its own marker - the settings screen's choice. */
    val visualizeHalfBeats: Boolean = true,
    /** Whether the half-beat click is chosen; heard only while [visualizeHalfBeats] is on. */
    val halfBeatSound: Boolean = true,
) {
    val minBpm: Int get() = Tempo.SUPPORTED_RANGE.first
    val maxBpm: Int get() = Tempo.SUPPORTED_RANGE.last
}

/**
 * Owns the metronome engine and the tap-tempo estimator. Contains no timing logic itself - the
 * engine keeps the beat, this class only forwards user intent and exposes state.
 */
class MetronomeViewModel(
    private val engine: Metronome,
    /**
     * What the metronome was last started at. Defaulted so a metronome without one still runs; it
     * simply opens at the standard tempo every time.
     */
    private val exerciseSetups: ExerciseSetupRepository = InMemoryExerciseSetupRepository(),
    private val tapTempo: TapTempo = TapTempo(),
    private val nanoTime: () -> Long = monotonicNanos,
    /**
     * Where this screen's click is shown outside it - on Android, the notification that keeps it
     * playing with the phone locked. Attached for exactly as long as this screen exists.
     */
    private val active: ActiveMetronome? = null,
) : ViewModel() {

    init {
        active?.attach(engine)
        // Before the state flow below reads the engine, so the screen opens on the remembered
        // tempo, time signature and beat sounds rather than on the defaults and then a correction.
        val remembered = exerciseSetups.setupOf(Exercise.METRONOME)
        val timeSignature = remembered.rememberedTimeSignature(TimeSignature.FOUR_FOUR)
        engine.setBpm(remembered.rememberedBpm(engine.state.value.bpm))
        engine.setTimeSignature(timeSignature)
        engine.setBeatSounds(remembered.rememberedBeatSounds(timeSignature.beatsPerBar))
        // The half-beat click is only heard while its markers show - see [setHalfBeatSound].
        engine.setHalfBeatSound(
            remembered.rememberedHalfBeatSound() && remembered.rememberedVisualizeHalfBeats(),
        )
    }

    // Kept here as well as given to the engine: the engine does not report it back, and the screen
    // draws every beat by it.
    private val beatSounds = MutableStateFlow(
        exerciseSetups.setupOf(Exercise.METRONOME)
            .rememberedBeatSounds(engine.state.value.beatsPerBar),
    )

    // Display-only: the engine has no notion of how its beats are drawn, so this goes straight
    // into the UI state rather than through a setter as the tempo and time signature do.
    private val visualizeHalfBeats = MutableStateFlow(
        exerciseSetups.setupOf(Exercise.METRONOME).rememberedVisualizeHalfBeats(),
    )

    // The player's choice, kept even while the markers are hidden so it comes back with them.
    private val halfBeatSound = MutableStateFlow(
        exerciseSetups.setupOf(Exercise.METRONOME).rememberedHalfBeatSound(),
    )

    val uiState: StateFlow<MetronomeUiState> =
        combine(engine.state, beatSounds, visualizeHalfBeats, halfBeatSound, ::toUiState)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STATE_TIMEOUT_MS),
                initialValue = toUiState(
                    engine.state.value,
                    beatSounds.value,
                    visualizeHalfBeats.value,
                    halfBeatSound.value,
                ),
            )

    /**
     * Shows or hides the half-beat markers, and remembers it. Hiding them silences the half-beat
     * click too; showing them again brings it back if it was on.
     */
    fun setVisualizeHalfBeats(visible: Boolean) {
        visualizeHalfBeats.value = visible
        applyHalfBeatSound()
        rememberCurrentSetup()
    }

    /** Turns the half-beat click on or off, and remembers it. Heard only while the markers show. */
    fun setHalfBeatSound(enabled: Boolean) {
        halfBeatSound.value = enabled
        applyHalfBeatSound()
        rememberCurrentSetup()
    }

    private fun applyHalfBeatSound() {
        engine.setHalfBeatSound(halfBeatSound.value && visualizeHalfBeats.value)
    }

    /** Writes the setup down with the tempo, bar and beat sounds as last remembered. */
    private fun rememberCurrentSetup() {
        val setup = exerciseSetups.setupOf(Exercise.METRONOME)
        val timeSignature = setup.rememberedTimeSignature(TimeSignature.FOUR_FOUR)
        remember(
            bpm = setup.rememberedBpm(engine.state.value.bpm),
            timeSignature = timeSignature,
            beatSounds = setup.rememberedBeatSounds(timeSignature.beatsPerBar),
        )
    }

    fun toggleRunning() {
        if (engine.state.value.isRunning) {
            engine.stop()
        } else {
            // The tempo it was started at becomes the tempo it opens at next time.
            val setup = exerciseSetups.setupOf(Exercise.METRONOME)
            remember(
                bpm = engine.state.value.bpm,
                timeSignature = setup.rememberedTimeSignature(TimeSignature.FOUR_FOUR),
                beatSounds = beatSounds.value,
            )
            engine.start()
        }
    }

    /** Stops the click: when the screen is left, or hidden where it may not play on in the background. */
    fun pause() {
        engine.stop()
    }

    fun setBpm(bpm: Int) {
        engine.setBpm(bpm)
    }

    fun nudgeBpm(delta: Int) {
        engine.setBpm(engine.state.value.bpm + delta)
    }

    fun tap() {
        tapTempo.tap(nanoTime())?.let(engine::setBpm)
    }

    /**
     * Switches the bar length mid-practice, and remembers it as the settings screen would, so the
     * settings screen shows it and the metronome opens on it next time. The tempo stays what was
     * last remembered - that is still Start's to write.
     */
    fun setTimeSignature(timeSignature: TimeSignature) {
        // Beats the old bar shares with the new one keep their sound.
        val sounds = beatSoundsFor(beatSounds.value, timeSignature.beatsPerBar)
        beatSounds.value = sounds
        engine.setBeatSounds(sounds)
        engine.setTimeSignature(timeSignature)
        val setup = exerciseSetups.setupOf(Exercise.METRONOME)
        remember(
            bpm = setup.rememberedBpm(engine.state.value.bpm),
            timeSignature = timeSignature,
            beatSounds = sounds,
        )
    }

    /**
     * Moves [beat] on to its next sound - normal, accent, silent, normal again - mid-practice, and
     * remembers it the way [setTimeSignature] remembers the bar length.
     */
    fun cycleBeatSound(beat: Int) {
        val current = beatSounds.value
        if (beat !in current.indices) return
        val sounds = current.toMutableList().also { it[beat] = it[beat].next() }
        beatSounds.value = sounds
        engine.setBeatSounds(sounds)
        val setup = exerciseSetups.setupOf(Exercise.METRONOME)
        remember(
            bpm = setup.rememberedBpm(engine.state.value.bpm),
            timeSignature = setup.rememberedTimeSignature(TimeSignature.FOUR_FOUR),
            beatSounds = sounds,
        )
    }

    /**
     * Writes the setup down, the half-beat choices as this screen holds them.
     */
    private fun remember(bpm: Int, timeSignature: TimeSignature, beatSounds: List<BeatSound>) {
        exerciseSetups.remember(
            Exercise.METRONOME,
            metronomeSetup(
                bpm = bpm,
                timeSignature = timeSignature,
                beatSounds = beatSounds,
                visualizeHalfBeats = visualizeHalfBeats.value,
                halfBeatSound = halfBeatSound.value,
            ),
        )
    }

    override fun onCleared() {
        // Stopped and let go of before it is released, so nothing outside this screen is left
        // showing - or able to start - a click that is going away.
        engine.stop()
        active?.detach(engine)
        engine.release()
        super.onCleared()
    }

    private fun toUiState(
        state: MetronomeEngineState,
        sounds: List<BeatSound>,
        showHalfBeats: Boolean,
        halfBeatClick: Boolean,
    ) = MetronomeUiState(
        bpm = state.bpm,
        isRunning = state.isRunning,
        beatsPerBar = state.beatsPerBar,
        currentBeat = state.beatInBar,
        beatSounds = beatSoundsFor(sounds, state.beatsPerBar),
        halfBeatActive = state.halfBeatActive,
        beatCounter = state.beatCounter,
        error = state.error,
        visualizeHalfBeats = showHalfBeats,
        halfBeatSound = halfBeatClick,
    )

    private companion object {
        const val STATE_TIMEOUT_MS = 5_000L
    }
}
