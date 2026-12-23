package com.lastwave.app.tv

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindowProvider
import coil.compose.AsyncImage
import coil.request.ImageRequest

internal class TvFocusMemory {
    var lastFocused by mutableStateOf<String?>(null)
}

internal val LocalTvFocusMemory = staticCompositionLocalOf { TvFocusMemory() }

/** Each destination owns its saved focus identity, independently of the navigation rail. */
@Composable
internal fun TvFocusScope(content: @Composable () -> Unit) {
    var lastFocused by rememberSaveable { mutableStateOf<String?>(null) }
    val memory = remember { TvFocusMemory().apply { this.lastFocused = lastFocused } }
    val fallback = remember { FocusRequester() }
    var hasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(memory.lastFocused) { lastFocused = memory.lastFocused }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        if (!hasFocus) fallback.requestFocus()
    }
    CompositionLocalProvider(LocalTvFocusMemory provides memory) {
        Box(Modifier.fillMaxSize().focusRequester(fallback).onFocusChanged { hasFocus = it.hasFocus }.focusRestorer().focusGroup()) { content() }
    }
}

@Composable
internal fun TvAction(
    identity: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(11.dp),
    primary: Boolean = false,
    content: @Composable () -> Unit,
) {
    val memory = LocalTvFocusMemory.current
    val inDialog = LocalView.current.parent is DialogWindowProvider
    val slot = currentCompositeKeyHash
    val focusIdentity = "$slot:$identity"
    val requester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(focusIdentity) {
        if (!inDialog) {
            if (focused) memory.lastFocused = focusIdentity
            else if (memory.lastFocused == focusIdentity) requester.requestFocus()
        }
    }
    val cardShape = shape
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.05f else 1f,
        animationSpec = tvSpring(TvSpringPreset.SNAPPY),
        label = "tvFocusScale",
    )
    val elevation by animateFloatAsState(
        targetValue = if (focused) 10f else 0f,
        animationSpec = tvTween(TvDuration.FAST),
        label = "tvFocusElevation",
    )
    // tvOS platter: focusing a control inverts it to white with dark text;
    // at rest it sits on a faint glass fill with a hairline edge. A primary
    // control stays on the white platter even unfocused.
    val lit = focused || primary
    val container by animateColorAsState(
        targetValue = if (lit) TvGlass.Platter else TvGlass.Fill,
        animationSpec = tween(durationMillis = 160),
        label = "tvFocusContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = if (lit) TvGlass.OnPlatter else TvGlass.TextPrimary,
        animationSpec = tween(durationMillis = 160),
        label = "tvFocusContent",
    )
    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                shadowElevation = elevation
                this.shape = cardShape
            }
            .focusRequester(requester)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused && !inDialog) memory.lastFocused = focusIdentity
            }
            .clip(cardShape)
            .clickable(onClick = onClick),
        shape = cardShape,
        color = container,
        contentColor = contentColor,
        border = BorderStroke(1.dp, if (lit) TvGlass.Platter else TvGlass.Hairline),
    ) { content() }
}

@Composable
fun TvButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TvAction(label, onClick, modifier.defaultMinSize(minHeight = 44.dp)) {
        Box(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
            Text(
                label,
                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, lineHeight = 18.sp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A round glass icon control — transport buttons on the player. */
@Composable
internal fun TvIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    primary: Boolean = false,
    active: Boolean = false,
) {
    TvAction(label, onClick, modifier, shape = CircleShape, primary = primary) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = label,
                modifier = Modifier.size(if (primary) 30.dp else 24.dp),
                tint = if (active) MaterialTheme.colorScheme.primary else Color.Unspecified,
            )
        }
    }
}

/** A compact icon control with a state caption underneath. */
@Composable
internal fun TvIconToggle(
    icon: ImageVector,
    label: String,
    caption: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
) {
    TvAction(label, onClick, modifier, shape = RoundedCornerShape(14.dp)) {
        Column(
            Modifier
                .padding(horizontal = 12.dp, vertical = 9.dp)
                .width(72.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                icon,
                contentDescription = label,
                modifier = Modifier.size(22.dp),
                tint = if (active) MaterialTheme.colorScheme.primary else LocalContentColor.current,
            )
            Text(
                caption,
                style = TextStyle(fontSize = 11.sp, lineHeight = 13.sp),
                color = LocalContentColor.current.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun TvHeading(text: String) {
    Text(
        text,
        style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
        color = TvGlass.TextPrimary.copy(alpha = 0.88f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(vertical = 10.dp),
    )
}

@Composable
fun TvMessage(text: String, onRetry: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(text, style = MaterialTheme.typography.titleMedium)
        if (onRetry != null) TvButton("Retry", onRetry)
    }
}

@Composable
fun TvArtwork(url: String?, modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(10.dp)) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(TvGlass.Placeholder),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.22f),
            modifier = Modifier.fillMaxSize(0.34f),
        )
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(url).size(640).crossfade(false).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * The tvOS lockup: bare artwork that lifts on focus with its captions below.
 * Captions never sit on a platter; they brighten and step down out of the
 * way of the grown artwork instead.
 */
@Composable
fun TvCard(
    title: String,
    subtitle: String?,
    artworkUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    circle: Boolean = false,
    aspectRatio: Float = 1f,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = if (circle) CircleShape else RoundedCornerShape(10.dp)
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.07f else 1f,
        animationSpec = tvSpring(TvSpringPreset.SNAPPY),
        label = "lockupScale",
    )
    val elevation by animateFloatAsState(
        targetValue = if (focused) 18f else 0f,
        animationSpec = tvTween(TvDuration.FAST),
        label = "lockupElevation",
    )
    val captionDrop by animateDpAsState(
        targetValue = if (focused) 7.dp else 0.dp,
        animationSpec = tvSpring(TvSpringPreset.SNAPPY),
        label = "captionDrop",
    )
    Column(modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    shadowElevation = elevation
                    this.shape = shape
                }
                .focusable(interactionSource = interaction)
                .clip(shape)
                .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        ) {
            if (artworkUrl.isNullOrBlank()) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF2B2B36), Color(0xFF16161D))),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        title,
                        style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp),
                        color = TvGlass.TextPrimary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            } else {
                TvArtwork(artworkUrl, Modifier.fillMaxSize(), shape)
            }
        }
        if (!artworkUrl.isNullOrBlank()) Column(
            Modifier
                .offset(y = captionDrop)
                .padding(top = 8.dp),
        ) {
            Text(
                title,
                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, lineHeight = 15.sp),
                color = if (focused) TvGlass.TextPrimary else TvGlass.TextPrimary.copy(alpha = 0.86f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = TextStyle(fontSize = 11.sp, lineHeight = 14.sp),
                    color = TvGlass.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun TvTrackRow(
    title: String,
    subtitle: String?,
    artworkUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TvAction("$title:$subtitle", onClick, Modifier.weight(1f).heightIn(min = 72.dp)) {
            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                TvArtwork(artworkUrl, Modifier.size(60.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        trailing?.invoke()
    }
}
