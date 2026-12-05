package com.lastwave.app.ui.player

import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lastwave.app.playback.PlayableTrack
import com.lastwave.app.playback.PlaybackProgressState
import com.lastwave.app.ui.common.ArtworkImage
import kotlinx.coroutines.flow.StateFlow

/**
 * Dynamic Island — a floating now-playing capsule that rides over the app's
 * content. Four looks (pill / wave / card / bar), two placements (top / bottom)
 * and two densities (compact / expanded), all chosen in Settings -> Now Playing.
 * Tapping it opens the full player, exactly like the floating button it can
 * replace.
 */
@Composable
fun DynamicIslandOverlay(
    track: PlayableTrack,
    progressState: StateFlow<PlaybackProgressState>?,
    isPlaying: Boolean,
    position: String,
    size: String,
    style: String,
    modifier: Modifier = Modifier,
    onExpand: () -> Unit,
) {
    val fraction = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(progressState, track.durationMs) {
        progressState?.collect { s ->
            val dur = s.durationMs.takeIf { it > 0 } ?: track.durationMs ?: 0L
            fraction.floatValue = if (dur > 0) {
                (s.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
        }
    }
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = if (position == "bottom") Alignment.BottomCenter else Alignment.TopCenter,
    ) {
        val edgePad = if (position == "bottom") 112.dp else 22.dp
        val padModifier = if (position == "bottom") {
            Modifier.padding(bottom = edgePad)
        } else {
            Modifier.padding(top = edgePad)
        }
        val expanded = size == "expanded"
        Column(
            modifier = padModifier,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when (style) {
                "wave" -> IslandWave(track, isPlaying, expanded, onExpand)
                "card" -> IslandCard(track, fraction.floatValue, expanded, onExpand)
                "bar" -> IslandBar(track, fraction.floatValue, expanded, onExpand)
                else -> IslandPill(track, isPlaying, expanded, onExpand)
            }
        }
    }
}

private fun Modifier.islandGlass(shape: RoundedCornerShape = RoundedCornerShape(percent = 50)): Modifier =
    this
        .clip(shape)
        .background(Color.Black.copy(alpha = 0.72f))
        .border(1.dp, Color.White.copy(alpha = 0.10f), shape)

@Composable
private fun Modifier.islandTap(onExpand: () -> Unit): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    return this.clickable(interactionSource = interactionSource, indication = null, onClick = onExpand)
}

@Composable
private fun IslandHeaderArt(track: PlayableTrack, size: Dp, corner: RoundedCornerShape = CircleShape) {
    ArtworkImage(
        name = track.title,
        artist = track.artist,
        embeddedUrl = track.artworkUrl,
        fallbackIcon = Icons.Rounded.MusicNote,
        modifier = Modifier.size(size).clip(corner),
        decodeSizePx = 96,
    )
}

/** Style 1 — classic capsule: artwork, title, living equalizer bars. */
@Composable
private fun IslandPill(track: PlayableTrack, isPlaying: Boolean, expanded: Boolean, onExpand: () -> Unit) {
    Row(
        modifier = Modifier
            .islandGlass()
            .islandTap(onExpand)
            .padding(horizontal = 14.dp, vertical = if (expanded) 12.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        IslandHeaderArt(track, if (expanded) 44.dp else 34.dp)
        Column {
            Text(
                text = track.title,
                style = if (expanded) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (expanded) {
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.62f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(4.dp))
        IslandBars(isPlaying = isPlaying, bars = if (expanded) 4 else 3, maxH = if (expanded) 18.dp else 14.dp)
    }
}

/** Style 2 — wave: the equalizer IS the island, title rides underneath. */
@Composable
private fun IslandWave(track: PlayableTrack, isPlaying: Boolean, expanded: Boolean, onExpand: () -> Unit) {
    Column(
        modifier = Modifier
            .islandGlass()
            .islandTap(onExpand)
            .padding(horizontal = 18.dp, vertical = if (expanded) 14.dp else 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        IslandBars(isPlaying = isPlaying, bars = if (expanded) 11 else 7, maxH = if (expanded) 26.dp else 18.dp, barWidth = 4.dp)
        Text(
            text = track.title,
            style = if (expanded) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Style 3 — card: a wider rounded card with artwork, words and a progress line. */
@Composable
private fun IslandCard(track: PlayableTrack, fraction: Float, expanded: Boolean, onExpand: () -> Unit) {
    Box(
        modifier = Modifier
            .islandGlass(RoundedCornerShape(22.dp))
            .islandTap(onExpand)
            .padding(0.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth(0.66f)) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = if (expanded) 12.dp else 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IslandHeaderArt(track, if (expanded) 46.dp else 38.dp, RoundedCornerShape(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = if (expanded) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.62f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IslandFractionLine(fraction, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
        }
    }
}

/** Style 4 — bar: a slim minimal strip with the title and a hairline progress. */
@Composable
private fun IslandBar(track: PlayableTrack, fraction: Float, expanded: Boolean, onExpand: () -> Unit) {
    Column(
        modifier = Modifier
            .islandGlass()
            .islandTap(onExpand)
            .padding(horizontal = 16.dp, vertical = if (expanded) 10.dp else 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = track.title + "  •  " + track.artist,
            style = if (expanded) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        IslandFractionLine(fraction)
    }
}

@Composable
private fun IslandFractionLine(fraction: Float, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color.White.copy(alpha = 0.18f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.85f)),
        )
    }
}

@Composable
private fun IslandBars(isPlaying: Boolean, bars: Int, maxH: Dp, barWidth: Dp = 3.dp) {
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "islandBars")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        repeat(bars) { i ->
            val phase by transition.animateFloat(
                initialValue = 0.35f,
                targetValue = 1f,
                animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                    animation = androidx.compose.animation.core.tween(
                        durationMillis = 520 + i * 110,
                        easing = androidx.compose.animation.core.LinearEasing,
                    ),
                    repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
                ),
                label = "islandBar$i",
            )
            val h = if (isPlaying) maxH * phase else maxH * 0.3f
            Box(
                modifier = Modifier
                    .size(width = barWidth, height = h)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.9f)),
            )
        }
    }
}
