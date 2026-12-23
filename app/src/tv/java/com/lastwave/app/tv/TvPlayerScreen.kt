package com.lastwave.app.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.lastwave.app.playback.MusicPlayer
import com.lastwave.app.playback.PlayableTrack
import com.lastwave.app.playback.automix.api.DeckBlendTelemetry
import com.lastwave.app.ui.player.PlayerViewModel
import com.lastwave.app.ui.common.ArtworkImage
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TvNowPlayingScreen(
    onNavigate: (String) -> Unit,
    viewModel: PlayerViewModel = LocalTvPlayerViewModel.current ?: hiltViewModel(),
) {
    val stableState = remember(viewModel) {
        viewModel.fullPlayerState.map { it.copy(deckBlendTelemetry = DeckBlendTelemetry.IDLE) }.distinctUntilChanged()
    }
    val state by stableState.collectAsStateWithLifecycle(initialValue = viewModel.fullPlayerState.value)
    val extras: TvPlayerViewModel = hiltViewModel()
    val preferences by viewModel.settings.collectAsStateWithLifecycle()
    val keys by extras.likedKeys.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf("Now playing") }
    var playlist by remember { mutableStateOf<PlayableTrack?>(null) }
    var options by remember { mutableStateOf<PlayableTrack?>(null) }
    var output by remember { mutableStateOf<String?>(null) }
    var video by remember { mutableStateOf<PlayableTrack?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    val nowPlayingTab = remember { FocusRequester() }
    var restoreTabFocus by remember { mutableStateOf(false) }
    val message by extras.message.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.toastMessage.collect { notice = it } }
    BackHandler(tab != "Now playing") { tab = "Now playing"; restoreTabFocus = true }
    LaunchedEffect(restoreTabFocus) {
        if (restoreTabFocus) { nowPlayingTab.requestFocus(); restoreTabFocus = false }
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("Now playing", "Queue", "Lyrics").forEach { label ->
                TvTabPill(
                    label = label,
                    selected = tab == label,
                    onClick = { tab = label },
                    modifier = if (label == "Now playing") Modifier.focusRequester(nowPlayingTab) else Modifier,
                )
            }
            TvTabPill(label = "Automix", selected = false, onClick = { onNavigate("tv_automix") })
        }
        when (tab) {
            "Queue" -> TvPlayerQueue(state, viewModel.player, Modifier.weight(1f))
            "Lyrics" -> TvPlayerLyrics(viewModel, Modifier.weight(1f))
            else -> LazyColumn(
                Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    val track = state.current
                    if (track == null) {
                        TvMessage("Choose music from Home, Library or Search to start listening.")
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            ArtworkImage(
                                name = track.title, artist = track.artist, embeddedUrl = track.artworkUrl,
                                fallbackIcon = Icons.Rounded.MusicNote, decodeSizePx = 640,
                                modifier = Modifier.size(216.dp).shadow(16.dp, RoundedCornerShape(28.dp))
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Text(
                                        track.title,
                                        style = MaterialTheme.typography.headlineMedium,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TvMiniEqualizer(active = state.isPlaying)
                                }
                                Text(track.artist, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                track.album?.takeIf(String::isNotBlank)?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
                                Text(
                                    if (state.isBuffering) "Buffering…" else state.sourceLabel,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                state.audioCodec?.let { codec ->
                                    Text(
                                        listOfNotNull(codec, state.bitrateKbps?.let { "$it kbps" }, state.samplingRateKHz?.let { "$it kHz" }).distinct().joinToString(" · "),
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                }
                            }
                        }
                    }
                }
                if (state.current != null) {
                    item { TvPlayerProgress(viewModel.player) }
                    item {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TvIconButton(Icons.Rounded.SkipPrevious, "Previous", viewModel.player::previous)
                            TvIconButton(Icons.Rounded.Replay10, "Back 10 seconds", { seekRelative(viewModel.player, -10_000L) })
                            TvIconButton(
                                if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                if (state.isPlaying) "Pause" else "Play",
                                viewModel.player::togglePlayPause,
                                size = 72.dp,
                                primary = true,
                            )
                            TvIconButton(Icons.Rounded.Forward10, "Forward 10 seconds", { seekRelative(viewModel.player, 10_000L) })
                            TvIconButton(Icons.Rounded.SkipNext, "Next", viewModel.player::next)
                            TvIconButton(Icons.Rounded.Stop, "Stop", viewModel.player::pause)
                        }
                    }
                    item {
                        val track = state.current ?: return@item
                        val liked = extras.isLiked(track, keys)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            TvIconToggle(
                                if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                "Like", if (liked) "Liked" else "Like",
                                { viewModel.toggleLiked(track) },
                                active = liked,
                            )
                            TvIconToggle(Icons.Rounded.Shuffle, "Shuffle", if (state.shuffleEnabled) "On" else "Off", viewModel.player::toggleShuffle, active = state.shuffleEnabled)
                            TvIconToggle(Icons.Rounded.Repeat, "Repeat", repeatLabel(state.repeatMode), viewModel.player::cycleRepeatMode, active = state.repeatMode != Player.REPEAT_MODE_OFF)
                            TvIconToggle(Icons.Rounded.PlaylistAdd, "Add to playlist", "Add", { playlist = track })
                            TvIconToggle(Icons.Rounded.MoreHoriz, "More actions", "More", { options = track })
                        }
                    }
                    item {
                        val track = state.current ?: return@item
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            TvIconToggle(Icons.Rounded.Speed, "Playback speed", "${state.speed}×", {
                                val speeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)
                                viewModel.player.setSpeed(speeds.firstOrNull { it > state.speed } ?: speeds.first())
                            })
                            TvIconToggle(Icons.Rounded.GraphicEq, "Pitch", "${state.pitch}×", {
                                viewModel.player.setPitch(if (state.pitch >= 1.5f) 0.5f else (state.pitch + 0.1f).coerceAtMost(1.5f))
                            })
                            TvIconToggle(Icons.Rounded.RestartAlt, "Reset speed and pitch", "Reset", viewModel.player::resetPlaybackParameters)
                            TvIconToggle(
                                Icons.Rounded.Bedtime, "Sleep timer",
                                state.sleepTimerRemainingMs?.let { tvTime(it) } ?: "Off",
                                viewModel.player::cycleSleepTimer,
                            )
                            if (state.sleepTimerRemainingMs != null) {
                                TvIconToggle(Icons.Rounded.AlarmOff, "Cancel sleep timer", "Cancel", { viewModel.player.setSleepTimerMinutes(0) })
                            }
                            TvIconToggle(Icons.Rounded.VolumeDown, "Volume down", "Quieter", { viewModel.player.setAppVolume(state.appVolume - 0.1f) })
                            TvIconToggle(Icons.Rounded.VolumeUp, "Volume up", "Louder", { viewModel.player.setAppVolume(state.appVolume + 0.1f) })
                            TvIconToggle(Icons.Rounded.Tune, "Audio settings", "Audio", { onNavigate("tv_audio_settings") })
                            TvIconToggle(Icons.Rounded.Cast, "Cast", "Devices", { output = "cast" })
                            if (preferences.musicVideoEnabled) TvIconToggle(Icons.Rounded.OndemandVideo, "Music video", "Video", { video = track })
                        }
                    }
                }
                state.error?.let { error -> item { TvMessage(error, viewModel.player::resume) } }
                (notice ?: message)?.let { text -> item { Text(text, style = MaterialTheme.typography.bodyLarge) } }
                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }
    playlist?.let { track -> TvAddToPlaylistDialog(track, { playlist = null }, viewModel) }
    options?.let { track -> TvTrackActions(track, { options = null }, viewModel) }
    if (output == "cast") TvPlayerCastDialog(viewModel.player, { output = null })
    video?.let { track -> TvPlayerVideoDialog(track, viewModel.player, { video = null }) }
}

@Composable
private fun TvPlayerProgress(player: MusicPlayer) {
    val progress by player.progressState.collectAsStateWithLifecycle()
    var pending by remember { mutableStateOf<Float?>(null) }
    var focused by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("${tvTime(progress.positionMs)} / ${tvTime(progress.durationMs)}", style = MaterialTheme.typography.titleMedium)
        if (progress.durationMs > 0L) {
            Slider(
                value = pending ?: (progress.positionMs.toFloat() / progress.durationMs).coerceIn(0f, 1f),
                onValueChange = { pending = it },
                onValueChangeFinished = {
                    pending?.let { player.seekTo((it * progress.durationMs).toLong()) }
                    pending = null
                },
                modifier = Modifier.fillMaxWidth().height(56.dp)
                    .onPreviewKeyEvent { event ->
                        // Sliders otherwise consume every arrow, trapping remote focus on the seekbar.
                        val direction = when (event.key) {
                            Key.DirectionUp -> FocusDirection.Up
                            Key.DirectionDown -> FocusDirection.Down
                            else -> null
                        }
                        if (direction == null) false else {
                            if (event.type == KeyEventType.KeyDown) focus.moveFocus(direction)
                            true
                        }
                    }
                    .onFocusChanged { focused = it.hasFocus }
                    .border(2.dp, if (focused) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp)
                    .semantics { contentDescription = "Seek playback" },
            )
        }
    }
}

internal fun seekRelative(player: MusicPlayer, offsetMs: Long) {
    val progress = player.progressState.value
    val position = (progress.positionMs + offsetMs).coerceAtLeast(0L)
    player.seekTo(if (progress.durationMs > 0) position.coerceAtMost(progress.durationMs) else position)
}

internal fun tvTime(ms: Long): String {
    val seconds = ms.coerceAtLeast(0L) / 1_000L
    return if (seconds >= 3_600L) "%d:%02d:%02d".format(seconds / 3_600L, seconds / 60L % 60L, seconds % 60L)
    else "%d:%02d".format(seconds / 60L, seconds % 60L)
}

private fun repeatLabel(mode: Int) = when (mode) {
    Player.REPEAT_MODE_ONE -> "One"
    Player.REPEAT_MODE_ALL -> "All"
    else -> "Off"
}
