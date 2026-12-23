package com.lastwave.app.tv

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.lastwave.app.R
import com.lastwave.app.ui.common.ArtworkImage
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.lastwave.app.playback.PlayableTrack
import com.lastwave.app.ui.common.ArtworkViewModel
import com.lastwave.app.ui.common.LocalArtworkCellular
import com.lastwave.app.ui.common.LocalArtworkViewModel
import com.lastwave.app.ui.navigation.*
import com.lastwave.app.ui.player.LocalAddToPlaylist
import com.lastwave.app.ui.player.LocalMusicPlayer
import com.lastwave.app.ui.player.PlayerViewModel
import com.lastwave.app.ui.theme.LocalLiquidGlass
import com.lastwave.app.ui.theme.Md3SchemeBuilder
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.delay

@Composable
fun TvApp() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val player: PlayerViewModel = hiltViewModel()
    val artwork: ArtworkViewModel = hiltViewModel()
    val cellular by artwork.isCellular.collectAsStateWithLifecycle()
    var addTrack by remember { mutableStateOf<PlayableTrack?>(null) }
    var playbackNotice by remember { mutableStateOf<String?>(null) }
    val bridge: AppRouteNavBridge = hiltViewModel()
    val pendingRoute by bridge.routeNavigator.pendingRoute.collectAsStateWithLifecycle()
    val artists: ArtistAlbumNavBridge = hiltViewModel()
    val genres: GenreExplorerNavBridge = hiltViewModel()
    val genre by genres.pendingGenre.collectAsStateWithLifecycle()
    val navigate: (String) -> Unit = { target -> nav.navigate(target) { launchSingleTop = true } }

    LaunchedEffect(pendingRoute, route) {
        if (pendingRoute != null && route != null && route != Screen.Splash.route && route != Screen.Login.route) {
            navigate(pendingRoute!!)
            bridge.routeNavigator.consumeRoute()
        }
    }
    LaunchedEffect(Unit) {
        artists.navigator.events.collect { target ->
            when (target) {
                is ArtistAlbumNavTarget.Artist -> nav.navigate(Screen.ArtistDetail.createRoute(target.name, target.browseId))
                is ArtistAlbumNavTarget.Album -> nav.navigate(Screen.AlbumDetail.createRoute(target.title, target.artist, target.browseId))
            }
        }
    }
    LaunchedEffect(player) { player.toastMessage.collect { playbackNotice = it } }
    LaunchedEffect(playbackNotice) {
        if (playbackNotice != null) { delay(4_000); playbackNotice = null }
    }
    LaunchedEffect(genre) { if (genre != null) navigate(Screen.Genres.route) }

    val type = MaterialTheme.typography
    val tvType = remember(type) {
        type.copy(
            bodyLarge = type.bodyLarge.copy(fontSize = 18.sp, lineHeight = 26.sp),
            bodyMedium = type.bodyMedium.copy(fontSize = 18.sp, lineHeight = 26.sp),
            titleMedium = type.titleMedium.copy(fontSize = 20.sp, lineHeight = 28.sp),
            titleLarge = type.titleLarge.copy(fontSize = 24.sp, lineHeight = 32.sp),
            labelLarge = type.labelLarge.copy(fontSize = 18.sp, lineHeight = 24.sp),
        )
    }
    CompositionLocalProvider(
        LocalMusicPlayer provides player.player,
        LocalTvPlayerViewModel provides player,
        LocalAddToPlaylist provides { addTrack = it },
        LocalArtworkViewModel provides artwork,
        LocalArtworkCellular provides cellular,
        LocalLiquidGlass provides false,
    ) {
        // The TV shell always renders the luxury-dark canvas: dark surfaces,
        // hairline borders and the app's lime accent — never the phone's theme.
        MaterialTheme(colorScheme = Md3SchemeBuilder.buildDarkScheme("C9FB00", amoled = false), typography = tvType, shapes = MaterialTheme.shapes) {
            val nowPlayingState by remember(player) {
                player.fullPlayerState
                    .map { Triple(it.current?.artworkUrl, it.isPlaying, it.current?.title) }
                    .distinctUntilChanged()
            }.collectAsStateWithLifecycle(initialValue = player.fullPlayerState.value.let { Triple(it.current?.artworkUrl, it.isPlaying, it.current?.title) })
            Surface(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().tvCanvasBackdrop(nowPlayingState.first)) {
                    Column(Modifier.fillMaxSize().padding(horizontal = 38.dp, vertical = 18.dp)) {
                        if (route !in listOf(Screen.Splash.route, Screen.Login.route)) {
                            val contentFocus = remember { FocusRequester() }
                            TvTopBar(
                                route = route,
                                playing = nowPlayingState.second,
                                canGoBack = nav.previousBackStackEntry != null,
                                onNavigate = { target ->
                                    nav.navigate(target) {
                                        popUpTo(Screen.MainShell.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onBack = { nav.popBackStack() },
                                contentFocus = contentFocus,
                            )
                            Box(Modifier.weight(1f).fillMaxWidth().focusRequester(contentFocus)) { TvNavHost(nav) }
                        } else {
                            Box(Modifier.weight(1f).fillMaxWidth()) { TvNavHost(nav) }
                        }
                        if (route !in listOf(Screen.Splash.route, Screen.Login.route, "tv_player") && nowPlayingState.third != null) {
                            TvMiniPlayer(
                                title = nowPlayingState.third.orEmpty(),
                                artworkUrl = nowPlayingState.first,
                                playing = nowPlayingState.second,
                                onClick = { nav.navigate("tv_player") { launchSingleTop = true } },
                                onToggle = { player.player.togglePlayPause() },
                                onNext = { player.player.next() },
                            )
                        }
                    }
                    addTrack?.let { track -> TvAddToPlaylistDialog(track, { addTrack = null }, player) }
                    playbackNotice?.let { message ->
                        Box(Modifier.fillMaxSize().padding(48.dp), contentAlignment = Alignment.BottomCenter) {
                            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.inverseSurface, contentColor = MaterialTheme.colorScheme.inverseOnSurface) {
                                Text(message, Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvTopBar(
    route: String?,
    playing: Boolean,
    canGoBack: Boolean,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit,
    contentFocus: FocusRequester,
) {
    val tabs = listOf(
        "Home" to Screen.MainShell.route,
        "Library" to Screen.Playlist.route,
        "Explore" to "tv_explore",
    )
    val searchRoute = remember { Screen.Search.createRoute() }
    val tabFocus = remember { FocusRequester() }
    Box(Modifier.fillMaxWidth().padding(bottom = 18.dp)) {
        // The brand mark, the way the phone's Home heading shows it.
        Icon(
            painter = painterResource(R.drawable.ic_lastwave_logo_mono),
            contentDescription = "LastWave",
            tint = TvGlass.TextPrimary,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(26.dp),
        )
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .clip(CircleShape)
                .background(TvGlass.Bar)
                .padding(4.dp)
                .focusRestorer(tabFocus)
                .focusGroup(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { (label, target) ->
                TvTabPill(
                    label = label,
                    selected = route == target,
                    hoverSwitch = true,
                    onClick = { onNavigate(target) },
                    modifier = Modifier.focusProperties { down = contentFocus },
                )
            }
            TvTabPill(
                label = "Now Playing",
                selected = route == "tv_player",
                hoverSwitch = false,
                onClick = { onNavigate("tv_player") },
                trailing = if (playing) {
                    { TvMiniEqualizer(active = true) }
                } else {
                    null
                },
                modifier = Modifier.focusProperties { down = contentFocus },
            )
            TvTabIcon(
                icon = Icons.Rounded.Search,
                contentDescription = "Search",
                selected = route == searchRoute,
                onClick = { onNavigate(searchRoute) },
                modifier = Modifier.focusProperties { down = contentFocus },
            )
            TvTabIcon(
                icon = Icons.Rounded.AutoAwesome,
                contentDescription = "Automix",
                selected = route == "tv_automix",
                onClick = { onNavigate("tv_automix") },
                modifier = Modifier.focusProperties { down = contentFocus },
            )
            TvTabIcon(
                icon = Icons.Rounded.Settings,
                contentDescription = "Settings",
                selected = route == Screen.Settings.route,
                onClick = { onNavigate(Screen.Settings.route) },
                modifier = Modifier.focusProperties { down = contentFocus },
            )
        }
        if (canGoBack) {
            TvTabPill(
                label = "Back",
                selected = false,
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .focusProperties { down = contentFocus },
            )
        }
    }
}

@Composable
internal fun TvTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hoverSwitch: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(focused) {
        if (hoverSwitch && focused) {
            kotlinx.coroutines.delay(140)
            onClick()
        }
    }
    // tvOS platter: a focused segment inverts to white with dark text; the
    // selected-but-unfocused one rests on a brighter glass fill. No growth on
    // focus — a segment that scaled would pull its rounded ends off-centre.
    val platter by animateColorAsState(
        targetValue = when {
            focused -> TvGlass.Platter
            selected -> TvGlass.FillSelected
            else -> Color.Transparent
        },
        animationSpec = tvTween(TvDuration.NORMAL),
        label = "tvPillPlatter",
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            focused -> TvGlass.OnPlatter
            selected -> TvGlass.TextPrimary
            else -> TvGlass.TextPrimary.copy(alpha = 0.66f)
        },
        animationSpec = tvTween(TvDuration.NORMAL),
        label = "tvPillContent",
    )
    Row(
        modifier = modifier
            .height(29.dp)
            .onFocusChanged { focused = it.isFocused }
            .clip(CircleShape)
            .background(platter)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            label,
            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 17.sp),
            color = contentColor,
            maxLines = 1,
        )
        trailing?.invoke()
    }
}

/** A round icon segment, for Search, Automix and Settings at the end of the tab bar. */
@Composable
private fun TvTabIcon(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val platter by animateColorAsState(
        targetValue = when {
            focused -> TvGlass.Platter
            selected -> TvGlass.FillSelected
            else -> Color.Transparent
        },
        animationSpec = tvTween(TvDuration.NORMAL),
        label = "tvIconPlatter",
    )
    val tint by animateColorAsState(
        targetValue = when {
            focused -> TvGlass.OnPlatter
            selected -> TvGlass.TextPrimary
            else -> TvGlass.TextPrimary.copy(alpha = 0.66f)
        },
        animationSpec = tvTween(TvDuration.NORMAL),
        label = "tvIconTint",
    )
    Box(
        modifier = modifier
            .height(29.dp)
            .onFocusChanged { focused = it.isFocused }
            .clip(CircleShape)
            .background(platter)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun TvMiniPlayer(
    title: String,
    artworkUrl: String?,
    playing: Boolean,
    onClick: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
) {
    Surface(
        Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        shape = RoundedCornerShape(18.dp),
        color = TvGlass.Bar,
        border = BorderStroke(1.dp, TvGlass.BorderSubtle),
    ) {
        Row(
            Modifier
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ArtworkImage(
                name = title,
                artist = "",
                embeddedUrl = artworkUrl,
                fallbackIcon = Icons.Rounded.MusicNote,
                decodeSizePx = 128,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp)),
            )
            Text(
                title,
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                color = TvGlass.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TvMiniEqualizer(active = playing)
            TvTabPill(if (playing) "Pause" else "Play", false, onToggle)
            TvTabPill("Next", false, onNext)
        }
    }
}
