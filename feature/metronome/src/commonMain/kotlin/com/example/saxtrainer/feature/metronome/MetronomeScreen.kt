package com.example.saxtrainer.feature.metronome

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.saxtrainer.core.designsystem.component.PracticeTitleActions
import com.example.saxtrainer.core.designsystem.component.PrimaryButton
import com.example.saxtrainer.core.designsystem.component.ScreenScaffold
import com.example.saxtrainer.core.designsystem.component.SecondaryButton
import com.example.saxtrainer.core.designsystem.theme.Dimens
import com.example.saxtrainer.core.designsystem.theme.SaxTrainerTheme
import com.example.saxtrainer.core.designsystem.theme.numericLarge
import com.example.saxtrainer.core.audio.metronome.BeatSound
import com.example.saxtrainer.core.audio.metronome.MetronomeError
import com.example.saxtrainer.core.music.TimeSignature

/** Stateless metronome UI: it renders [state] and reports intent, it never keeps time itself. */
@Composable
fun MetronomeScreen(
    state: MetronomeUiState,
    onToggleRunning: () -> Unit,
    onBpmChange: (Int) -> Unit,
    onNudgeBpm: (Int) -> Unit,
    onTap: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onSelectTimeSignature: (TimeSignature) -> Unit = {},
    onCycleBeatSound: (Int) -> Unit = {},
    onToggleHalfBeatMarkers: () -> Unit = {},
    onToggleHalfBeatSound: () -> Unit = {},
    isFavorite: Boolean = false,
    onToggleFavorite: ((Boolean) -> Unit)? = null,
) {
    ScreenScaffold(
        title = "Metronome",
        onBack = onBack,
        modifier = modifier,
        keepScreenOn = state.isRunning,
        // Here since the settings screen that used to offer it is out of use. Nothing to add to My
        // Lessons, since there is nothing here for a lesson to replay.
        titleActions = {
            PracticeTitleActions("Metronome", isFavorite, onToggleFavorite, onAddToLessons = null)
        },
        actions = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.spaceMd),
            ) {
                PrimaryButton(
                    text = if (state.isRunning) "Stop" else "Start",
                    onClick = onToggleRunning,
                    modifier = Modifier.weight(1f),
                )
            }
        },
    ) {
        Spacer(Modifier.height(Dimens.spaceLg))

        if (state.error != null) {
            ErrorCard(state.error)
            Spacer(Modifier.height(Dimens.spaceMd))
        }

        TempoDisplay(bpm = state.bpm, beatsPerBar = state.beatsPerBar)
        Spacer(Modifier.height(Dimens.spaceMd))

        BeatIndicator(
            beatsPerBar = state.beatsPerBar,
            currentBeat = state.currentBeat,
            beatSounds = state.beatSounds,
            halfBeatActive = state.halfBeatActive,
            isRunning = state.isRunning,
            visualizeHalfBeats = state.visualizeHalfBeats,
            onCycleBeatSound = onCycleBeatSound,
        )
        Text(
            text = "Tap a beat: normal, accent, silent",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Dimens.spaceLg))

        Slider(
            value = state.bpm.toFloat(),
            onValueChange = { onBpmChange(it.toInt()) },
            valueRange = state.minBpm.toFloat()..state.maxBpm.toFloat(),
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics { contentDescription = "Tempo ${state.bpm} BPM" },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm),
        ) {
            SecondaryButton(
                text = "-1",
                onClick = { onNudgeBpm(-1) },
                modifier = Modifier.weight(1f),
            )
            SecondaryButton(
                text = "-5",
                onClick = { onNudgeBpm(-5) },
                modifier = Modifier.weight(1f),
            )
            SecondaryButton(
                text = "+5",
                onClick = { onNudgeBpm(5) },
                modifier = Modifier.weight(1f),
            )
            SecondaryButton(
                text = "+1",
                onClick = { onNudgeBpm(1) },
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(Dimens.spaceMd))

        // The same choice as the settings screen's, here too so the bar can change mid-practice.
        // Rows of three: six buttons side by side leave no room for their labels on a phone.
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.spaceSm)) {
            metronomeTimeSignatures.chunked(TIME_SIGNATURES_PER_ROW).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm),
                ) {
                    row.forEach { timeSignature ->
                        val select = { onSelectTimeSignature(timeSignature) }
                        val buttonModifier = Modifier
                            .weight(1f)
                            .semantics { selected = timeSignature.beatsPerBar == state.beatsPerBar }
                        if (timeSignature.beatsPerBar == state.beatsPerBar) {
                            PrimaryButton(timeSignature.toString(), select, buttonModifier)
                        } else {
                            SecondaryButton(timeSignature.toString(), select, buttonModifier)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(Dimens.spaceMd))

        // Each filled while on, like the selected bar length above. The sound can only be chosen
        // while the markers show; with them hidden it is off and shown as off.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm),
        ) {
            ToggleButton(
                text = "Half beat markers",
                on = state.visualizeHalfBeats,
                onClick = onToggleHalfBeatMarkers,
                modifier = Modifier.weight(1f),
            )
            ToggleButton(
                text = "Half beat sound",
                on = state.visualizeHalfBeats && state.halfBeatSound,
                onClick = onToggleHalfBeatSound,
                enabled = state.visualizeHalfBeats,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(Dimens.spaceSm))
        SecondaryButton(text = "Tap tempo", onClick = onTap, modifier = Modifier.fillMaxWidth())

        Spacer(Modifier.height(Dimens.spaceLg))
    }
}

/** A button that is filled while [on], outlined while off. */
@Composable
private fun ToggleButton(
    text: String,
    on: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val toggleModifier = modifier.semantics { selected = on }
    if (on) {
        PrimaryButton(text, onClick, toggleModifier, enabled = enabled)
    } else {
        SecondaryButton(text, onClick, toggleModifier, enabled = enabled)
    }
}

@Composable
private fun TempoDisplay(bpm: Int, beatsPerBar: Int) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = bpm.toString(),
            style = numericLarge,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
        )
        Text(
            // The beat unit is always a quarter note among what the settings screen offers.
            text = "BPM  -  $beatsPerBar/4",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * The beats of the bar as same-size circles, and, when [visualizeHalfBeats] is on, a smaller circle
 * of its own color between one beat and the next: the midpoint between them, lit up in turn once it
 * has actually sounded.
 *
 * Each beat shows its sound - accent, normal, or a hollow ring for silent - and a tap moves it on to
 * the next. Every beat gets an equal share of the width, so even a bar of seven fits a phone and
 * leaves each beat a target large enough to hit while playing.
 */
@Composable
private fun BeatIndicator(
    beatsPerBar: Int,
    currentBeat: Int,
    beatSounds: List<BeatSound>,
    halfBeatActive: Boolean,
    isRunning: Boolean,
    visualizeHalfBeats: Boolean,
    onCycleBeatSound: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = if (isRunning) {
                    "Beat ${currentBeat + 1} of $beatsPerBar"
                } else {
                    "Metronome stopped"
                }
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (beat in 0 until beatsPerBar) {
            val sound = beatSounds.getOrNull(beat) ?: BeatSound.NORMAL
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = BEAT_TOUCH_HEIGHT)
                    .clip(MaterialTheme.shapes.medium)
                    .clickable(role = Role.Button, onClickLabel = "Change sound") {
                        onCycleBeatSound(beat)
                    }
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Beat ${beat + 1}: ${sound.label}"
                    },
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PulseCircle(
                    active = isRunning && beat == currentBeat,
                    size = Dimens.beatIndicatorSize,
                    // An accented beat is the color of a selected button even at rest, so it stands
                    // out from the others; when it sounds, only its size changes.
                    activeColor = when (sound) {
                        BeatSound.ACCENT -> MaterialTheme.colorScheme.primary
                        BeatSound.NORMAL -> MaterialTheme.colorScheme.secondary
                        BeatSound.SILENT -> MaterialTheme.colorScheme.primary
                    },
                    inactiveColor = when (sound) {
                        BeatSound.ACCENT -> MaterialTheme.colorScheme.primary
                        BeatSound.NORMAL -> MaterialTheme.colorScheme.surfaceContainerHighest
                        BeatSound.SILENT -> MaterialTheme.colorScheme.primaryContainer
                    },
                    hollow = sound == BeatSound.SILENT,
                    horizontalPadding = 0.dp,
                )
                if (visualizeHalfBeats) {
                    PulseCircle(
                        active = isRunning && halfBeatActive && beat == currentBeat,
                        size = Dimens.halfBeatIndicatorSize,
                        activeColor = MaterialTheme.colorScheme.tertiary,
                        inactiveColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        horizontalPadding = 0.dp,
                    )
                }
            }
        }
    }
}

private val BeatSound.label: String
    get() = when (this) {
        BeatSound.NORMAL -> "normal"
        BeatSound.ACCENT -> "accent"
        BeatSound.SILENT -> "silent"
    }

/**
 * One beat - or, smaller, the half beat after it - as a circle that scales up and switches from
 * [inactiveColor] to [activeColor] the moment it is the one sounding. A [hollow] circle is only its
 * outline: a beat that is counted but not heard.
 */
@Composable
private fun PulseCircle(
    active: Boolean,
    size: Dp,
    activeColor: Color,
    inactiveColor: Color,
    horizontalPadding: Dp = Dimens.spaceSm,
    hollow: Boolean = false,
) {
    val scale by animateFloatAsState(
        targetValue = if (active) 1f else 0.7f,
        label = "beatScale",
    )
    val color = if (active) activeColor else inactiveColor
    Box(
        modifier = Modifier
            .padding(horizontal = horizontalPadding)
            .size(size)
            .scale(scale)
            .then(
                if (hollow) {
                    Modifier.border(SILENT_BEAT_RING_WIDTH, color, CircleShape)
                } else {
                    Modifier.background(color, CircleShape)
                },
            ),
    )
}

@Composable
private fun ErrorCard(error: MetronomeError) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        ),
    ) {
        Text(
            text = when (error) {
                MetronomeError.AUDIO_UNAVAILABLE ->
                    "Audio output is unavailable. Close other apps using audio and try again."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(Dimens.cardPadding),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun MetronomeScreenPreview() {
    SaxTrainerTheme {
        MetronomeScreen(
            state = MetronomeUiState(bpm = 96, isRunning = true, currentBeat = 2),
            onToggleRunning = {},
            onBpmChange = {},
            onNudgeBpm = {},
            onTap = {},
            onBack = {},
        )
    }
}

private const val TIME_SIGNATURES_PER_ROW = 3

// The smallest target Material asks for, so a beat can be hit while holding the horn.
private val BEAT_TOUCH_HEIGHT = 48.dp

private val SILENT_BEAT_RING_WIDTH = 2.dp
