package com.example.saxtrainer.feature.metronome

import com.example.saxtrainer.core.audio.metronome.BeatSound
import com.example.saxtrainer.core.music.TimeSignature

/** Everything the metronome settings screen renders. */
data class MetronomeSetupUiState(
    val timeSignature: TimeSignature = TimeSignature.FOUR_FOUR,
    /** How each beat of the bar sounds, as last set on the practice screen; one entry per beat. */
    val beatSounds: List<BeatSound> = beatSoundsFor(emptyList(), timeSignature.beatsPerBar),
    val visualizeHalfBeats: Boolean = true,
    val halfBeatSound: Boolean = true,
) {
    /** Beat one's sound, as the first-beat accent choice shows it. */
    val accentFirstBeat: Boolean get() = beatSounds.firstOrNull() == BeatSound.ACCENT
}
