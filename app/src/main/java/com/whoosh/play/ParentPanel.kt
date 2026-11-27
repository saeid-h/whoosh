package com.whoosh.play

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.whoosh.audio.Tracks
import com.whoosh.game.Vec2
import com.whoosh.render.GlStage

data class PanelState(
    val choice: Choice,
    val allowed: Boolean,
    val problem: String?,
    val tv: String?,
    val lag: String?,
    val taping: Boolean,
    val music: Boolean,
    val testBuild: Boolean,
    /** The phone remote is wanted while the TV plays. */
    val remote: Boolean,
    val targets: List<Target>,
)

class PanelActions(
    val onTap: (Vec2) -> Unit,
    val onHub: () -> Unit,
    val onConnectTv: () -> Unit,
    val onMirror: () -> Unit,
    val onMusic: () -> Unit,
    val onRemote: () -> Unit,
    val onLanguage: () -> Unit,
    val onAddSong: () -> Unit,
    val onForgetSongs: () -> Unit,
    val onChoice: (Choice) -> Unit,
    val onColour: () -> Unit,
    val onStats: () -> Unit,
    val onZero: () -> Unit,
    val onFrame: () -> Unit,
    val onLagTest: () -> Unit,
    val onTape: () -> Unit,
    val onDeleteTapes: () -> Unit,
    val onAllow: () -> Unit,
)

/**
 * The phone's own screen: the stage while there is no TV, the remote with one if the parent wants it,
 * and the parent's buttons.
 */
@Composable
fun ParentPanel(state: PanelState, stage: GlStage, actions: PanelActions) {
    var open by remember { mutableStateOf(false) }
    var credits by remember { mutableStateOf(false) }
    MaterialTheme(colorScheme = darkColorScheme()) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (state.tv == null) {
                AndroidView({ StageView(it, stage, actions.onTap) }, Modifier.align(Alignment.Center))
            } else if (state.remote && state.targets.isNotEmpty()) {
                Remote(state.targets, actions.onTap, Modifier.align(Alignment.Center).fillMaxSize())
            } else {
                Text(
                    stringResource(R.string.on_tv, state.tv),
                    Modifier.align(Alignment.Center),
                    color = Color.DarkGray,
                )
            }
            Column(
                Modifier.align(Alignment.TopEnd).padding(16.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton({ open = !open }) { Text(stringResource(R.string.parent)) }
                state.problem?.let { Note(it) }
                state.lag?.let { Note(it) }
                if (!state.allowed && state.choice.source == SourceKind.CAMERA) {
                    Button(actions.onAllow) { Text(stringResource(R.string.allow_camera)) }
                }
            }
            if (open) Buttons(state, actions, { credits = true }, Modifier.align(Alignment.BottomCenter))
            if (credits) Credits { credits = false }
        }
    }
}

/** CC BY asks for these names to be shown to whoever uses the app. */
@Composable
private fun Credits(onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClose) { Text(stringResource(R.string.close)) } },
        title = { Text(stringResource(R.string.credits)) },
        text = {
            Text(
                stringResource(R.string.credits_text, Tracks.licensed.joinToString(", ") { it.title }),
                Modifier.verticalScroll(rememberScrollState()),
            )
        },
    )
}

@Composable
private fun Note(text: String) {
    Surface(color = Color(0xCC000000), contentColor = Color.White) {
        Text(text, Modifier.padding(8.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Buttons(
    state: PanelState,
    actions: PanelActions,
    onCredits: () -> Unit,
    modifier: Modifier,
) {
    val choice = state.choice
    Surface(modifier, color = Color(0xCC000000)) {
        FlowRow(
            Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(actions.onHub) { Text(stringResource(R.string.hub)) }
            if (state.tv == null) OutlinedButton(actions.onConnectTv) { Text(stringResource(R.string.connect_tv)) }
            OutlinedButton(actions.onMusic) {
                Text(stringResource(if (state.music) R.string.music_off else R.string.music_on))
            }
            OutlinedButton(actions.onRemote) {
                Text(stringResource(if (state.remote) R.string.remote_off else R.string.remote_on))
            }
            OutlinedButton(actions.onLanguage) { Text(stringResource(R.string.language)) }
            OutlinedButton(actions.onAddSong) { Text(stringResource(R.string.add_song)) }
            OutlinedButton(actions.onForgetSongs) { Text(stringResource(R.string.forget_songs)) }
            OutlinedButton(onCredits) { Text(stringResource(R.string.credits)) }
            OutlinedButton(actions.onMirror) { Text(stringResource(R.string.mirror)) }
            // One, two, a party, and round again; the button says what comes next.
            val next = when (choice.people) {
                1 -> 2
                2 -> PARTY
                else -> 1
            }
            OutlinedButton({ actions.onChoice(choice.copy(people = next)) }) {
                Text(stringResource(when (next) {
                    2 -> R.string.two_players
                    PARTY -> R.string.party
                    else -> R.string.one_player
                }))
            }
            OutlinedButton(actions.onFrame) { Text(stringResource(R.string.frame_again)) }
            OutlinedButton(actions.onColour) { Text(stringResource(R.string.ink_or_colour)) }
            OutlinedButton(actions.onZero) { Text(stringResource(R.string.zero_counts)) }
            OutlinedButton(actions.onLagTest) { Text(stringResource(R.string.tv_test)) }
            OutlinedButton(actions.onStats) { Text(stringResource(R.string.numbers)) }
            if (state.testBuild) {
                OutlinedButton(actions.onTape) {
                    Text(stringResource(if (state.taping) R.string.stop_tape else R.string.start_tape))
                }
                OutlinedButton(actions.onDeleteTapes) { Text(stringResource(R.string.delete_tapes)) }
            }
        }
    }
}
