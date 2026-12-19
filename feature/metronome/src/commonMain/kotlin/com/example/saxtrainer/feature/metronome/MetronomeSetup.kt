package com.example.saxtrainer.feature.metronome

import com.example.saxtrainer.core.audio.metronome.BeatSound
import com.example.saxtrainer.core.audio.metronome.defaultBeatSound
import com.example.saxtrainer.core.music.Tempo
import com.example.saxtrainer.core.music.TimeSignature
import com.example.saxtrainer.core.settings.ExerciseSetup
import com.example.saxtrainer.core.settings.exerciseSetup

/** The time signatures the metronome settings screen offers, in the order it lists them. */
val metronomeTimeSignatures: List<TimeSignature> = listOf(
    TimeSignature.TWO_FOUR,
    TimeSignature.THREE_FOUR,
    TimeSignature.FOUR_FOUR,
    TimeSignature(5, 4),
    TimeSignature(6, 4),
    TimeSignature(7, 4),
)

/**
 * [sounds] fitted to a bar of [beatsPerBar]: beats it already has keep their sound, so switching
 * from 4/4 to 5/4 keeps what was set for the first four; beats it lacks start as
 * [defaultBeatSound] says.
 */
internal fun beatSoundsFor(sounds: List<BeatSound>, beatsPerBar: Int): List<BeatSound> =
    List(beatsPerBar) { beat -> sounds.getOrNull(beat) ?: defaultBeatSound(beat) }

/** The sound a beat changes to when it is tapped: normal, then accent, then silent, then normal. */
internal fun BeatSound.next(): BeatSound = when (this) {
    BeatSound.NORMAL -> BeatSound.ACCENT
    BeatSound.ACCENT -> BeatSound.SILENT
    BeatSound.SILENT -> BeatSound.NORMAL
}

/**
 * How the metronome's setup is written down and read back.
 *
 * One exercise setup for the tempo, the time signature, the sound of each beat and the two half-beat
 * preferences, because it is kept the same way as every other tool's setup rather than as an app
 * setting: it is what this tool was last set to, not something any other tool obeys. The tempo is
 * remembered by the practice screen at Start, the time signature and the beat sounds also as they
 * are switched there, the rest by the settings screen as they are chosen; whichever one writes
 * writes all five, so none of them overwrites what the others chose.
 */
internal fun metronomeSetup(
    bpm: Int,
    timeSignature: TimeSignature,
    beatSounds: List<BeatSound>,
    visualizeHalfBeats: Boolean,
    halfBeatSound: Boolean,
): ExerciseSetup = exerciseSetup {
    put(KEY_TEMPO, bpm)
    put(KEY_BEATS_PER_BAR, timeSignature.beatsPerBar)
    putStrings(KEY_BEAT_SOUNDS, beatSoundsFor(beatSounds, timeSignature.beatsPerBar).map { it.name })
    put(KEY_VISUALIZE_HALF_BEATS, visualizeHalfBeats)
    put(KEY_HALF_BEAT_SOUND, halfBeatSound)
}

/** A remembered tempo, held to what the app supports whatever was stored. */
internal fun ExerciseSetup.rememberedBpm(default: Int): Int =
    int(KEY_TEMPO, default).coerceIn(Tempo.SUPPORTED_RANGE)

/** A remembered time signature, held to what the settings screen offers whatever was stored. */
internal fun ExerciseSetup.rememberedTimeSignature(default: TimeSignature): TimeSignature =
    metronomeTimeSignatures.firstOrNull {
        it.beatsPerBar == int(KEY_BEATS_PER_BAR, default.beatsPerBar)
    } ?: default

/**
 * How each beat of a bar of [beatsPerBar] sounds, as last set. A setup from before beats could be
 * set one by one has only the first-beat accent choice; that becomes beat one's sound.
 */
internal fun ExerciseSetup.rememberedBeatSounds(beatsPerBar: Int): List<BeatSound> {
    val stored = strings(KEY_BEAT_SOUNDS)?.map { name ->
        BeatSound.entries.firstOrNull { it.name == name } ?: BeatSound.NORMAL
    }
    if (stored != null) return beatSoundsFor(stored, beatsPerBar)
    val firstBeat = if (boolean(KEY_ACCENT_FIRST_BEAT, true)) BeatSound.ACCENT else BeatSound.NORMAL
    return beatSoundsFor(listOf(firstBeat), beatsPerBar)
}

/** Whether the midpoint between beats is marked with a small circle of its own, on by default. */
internal fun ExerciseSetup.rememberedVisualizeHalfBeats(default: Boolean = true): Boolean =
    boolean(KEY_VISUALIZE_HALF_BEATS, default)

/** Whether the midpoint between beats gets its own, softer click, on by default. */
internal fun ExerciseSetup.rememberedHalfBeatSound(default: Boolean = true): Boolean =
    boolean(KEY_HALF_BEAT_SOUND, default)

private const val KEY_TEMPO = "tempo"
private const val KEY_BEATS_PER_BAR = "beats_per_bar"
// Read only, from setups written before each beat could be set: see [rememberedBeatSounds].
private const val KEY_ACCENT_FIRST_BEAT = "accent_first_beat"
private const val KEY_BEAT_SOUNDS = "beat_sounds"
private const val KEY_VISUALIZE_HALF_BEATS = "visualize_half_beats"
private const val KEY_HALF_BEAT_SOUND = "half_beat_sound"
