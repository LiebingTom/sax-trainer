package com.example.saxtrainer.core.audio.metronome

/** How one beat of the bar sounds. A [SILENT] beat is still counted and shown, only not heard. */
enum class BeatSound {
    NORMAL,
    ACCENT,
    SILENT,
}

/**
 * The bar every metronome starts with: beat one accented, the rest normal. A beat beyond the end
 * of a shorter list set with [Metronome.setBeatSounds] falls back to this too.
 */
fun defaultBeatSound(beatInBar: Int): BeatSound =
    if (beatInBar == 0) BeatSound.ACCENT else BeatSound.NORMAL

/** What [beatInBar] sounds like in [sounds], falling back to [defaultBeatSound]. */
fun beatSoundOf(sounds: List<BeatSound>, beatInBar: Int): BeatSound =
    sounds.getOrNull(beatInBar) ?: defaultBeatSound(beatInBar)
