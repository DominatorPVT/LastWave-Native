package com.lastwave.app.tv

import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Luxury-dark glass palette for the TV shell. Neutral near-black canvas,
 * hairline borders and a white focus border; the app's lime accent stays the
 * single point of colour on top of this neutral ground.
 */
internal object TvGlass {
    val CanvasTop = Color(0xFF101014)
    val CanvasBottom = Color(0xFF07070A)
    val Bar = Color(0x521B1B26)
    /** Placeholder behind artwork that hasn't loaded. */
    val Placeholder = Color(0xFF2E2F33)
    /** Resting fill for buttons and rows. */
    val Fill = Color.White.copy(alpha = 0.10f)
    /** The selected-but-unfocused tab or segment. */
    val FillSelected = Color.White.copy(alpha = 0.28f)
    /** Hairline separators. */
    val Hairline = Color.White.copy(alpha = 0.10f)
    /** The focused platter: a focused control inverts to white with dark text. */
    val Platter = Color(0xFFFFFFFF)
    val OnPlatter = Color(0xFF0C0C0E)
    val BorderSubtle = Color(0xFF282834)
    val BorderFocused = Color(0xFFFFFFFF)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFA0A0AB)
    val Overlay = Color(0x331B1B26)
    val OverlayFocused = Color(0x40FFFFFF)
}

/**
 * One representative colour from the artwork, decoded through the app's shared
 * Coil loader (almost always a cache hit while something is playing) and read
 * with Palette off the main thread. Any failure falls back to null and the
 * canvas simply keeps its neutral gradient.
 */
@Composable
internal fun rememberTvArtworkTint(artworkUrl: String?): Color {
    val context = LocalContext.current
    var tint by remember { mutableStateOf(Color.Transparent) }
    LaunchedEffect(artworkUrl) {
        val url = artworkUrl?.takeIf { it.isNotBlank() } ?: run { tint = Color.Transparent; return@LaunchedEffect }
        val color = withContext(Dispatchers.IO) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(url)
                    .allowHardware(false)
                    .size(128)
                    .build()
                val bitmap = ((context.imageLoader.execute(request) as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
                    ?: return@runCatching null
                val palette = Palette.from(bitmap).clearFilters().maximumColorCount(24).generate()
                palette.dominantSwatch?.rgb
            }.getOrNull()
        } ?: return@LaunchedEffect
        // Keep it muted: mix the dominant colour towards the canvas so the
        // wash reads as ambience, never as a second accent.
        val base = Color(color)
        tint = Color(
            red = (base.red * 0.55f + TvGlass.CanvasTop.red * 0.45f),
            green = (base.green * 0.55f + TvGlass.CanvasTop.green * 0.45f),
            blue = (base.blue * 0.55f + TvGlass.CanvasTop.blue * 0.45f),
            alpha = 1f,
        )
    }
    val animated by animateColorAsState(tint, tvTween(TvDuration.CANVAS_TINT), label = "tvCanvasTint")
    return animated
}

/**
 * The screen-filling background: a soft top-to-bottom gradient with a wash of
 * the playing song's colour across the top, the way a premium TV player tints
 * its canvas. Drawn behind everything in one draw pass.
 */
@Composable
internal fun Modifier.tvCanvasBackdrop(artworkUrl: String?): Modifier {
    val tint = rememberTvArtworkTint(artworkUrl)
    return drawBehind {
        drawRect(Brush.verticalGradient(listOf(TvGlass.CanvasTop, TvGlass.CanvasBottom)))
        if (tint != Color.Transparent) {
            drawRect(
                Brush.radialGradient(
                    colors = listOf(tint.copy(alpha = 0.5f), Color.Transparent),
                    center = Offset(size.width * 0.5f, -size.height * 0.15f),
                    radius = size.width * 0.75f,
                ),
            )
        }
    }
}

/**
 * A tiny always-on equalizer: four lime bars breathing out of phase, shown
 * wherever playback is live. Idle state rests the bars at a low plateau.
 */
@Composable
internal fun TvMiniEqualizer(active: Boolean, modifier: Modifier = Modifier, barColor: Color = MaterialTheme.colorScheme.primary) {
    val transition = rememberInfiniteTransition(label = "tvMiniEq")
    val heights = listOf(0, 1, 2, 3).map { index ->
        val delay = index * 210
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 840, delayMillis = delay, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "tvMiniEqBar$index",
        )
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
        heights.forEachIndexed { index, value ->
            val fraction = if (active) value.value else 0.35f
            val barHeight: Dp = (4 + 9 * fraction).dp
            Box(
                Modifier
                    .width(3.dp)
                    .height(barHeight)
                    .graphicsLayer { alpha = if (active) 1f else 0.45f }
                    .clip(RoundedCornerShape(2.dp))
                    .background(barColor),
            )
        }
    }
}

