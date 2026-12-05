package com.lastwave.app.ui.lockscreen

import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.lastwave.app.data.lyrics.LyricLine
import com.lastwave.app.data.lyrics.LyricsRepository
import com.lastwave.app.data.lyrics.LyricsResult
import com.lastwave.app.playback.MusicPlayer
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Lock Screen Lyrics — draws the current synced lyric line over the keyguard
 * with a system overlay window (display-over-apps permission required; the
 * Settings toggle routes the user to the grant screen first). The window is
 * not focusable and not touchable, so it never steals touches from the lock
 * screen, and it simply fades to invisible when nothing is playing.
 *
 * The process stays alive while music plays because the media foreground
 * service lives in the same process, so a plain (non-foreground) service is
 * enough to keep the overlay attached.
 */
@AndroidEntryPoint
class LockScreenLyricsService : android.app.Service() {

    @Inject
    lateinit var musicPlayer: MusicPlayer

    @Inject
    lateinit var lyricsRepository: LyricsRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var windowManager: WindowManager? = null
    private var rootView: LinearLayout? = null
    private var lineView: TextView? = null
    private var nextView: TextView? = null

    private var lyricsLines: List<LyricLine> = emptyList()
    private var lyricsSynced = false
    private var plainText: String? = null
    private var lastLineIndex = -1
    private var loadedForTrack: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        setupOverlay()
        observePlayback()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun setupOverlay() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(12), dp(24), dp(16))
            background = GradientDrawable().apply {
                setColor(Color.argb(150, 8, 8, 10))
                cornerRadius = dp(26).toFloat()
            }
        }
        val line = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
            setShadowLayer(14f, 0f, 2f, Color.argb(190, 0, 0, 0))
            maxLines = 3
        }
        val next = TextView(this).apply {
            setTextColor(Color.argb(160, 255, 255, 255))
            textSize = 15f
            gravity = Gravity.CENTER
            maxLines = 2
            setPadding(0, dp(6), 0, 0)
        }
        container.addView(line)
        container.addView(next)
        rootView = container
        lineView = line
        nextView = next

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        )
        params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        params.y = dp(150)
        runCatching { windowManager?.addView(container, params) }
            .onFailure { android.util.Log.w(TAG, "Overlay add failed: ${it.message}") }
    }

    private fun observePlayback() {
        scope.launch {
            musicPlayer.chromeState.collect { chrome ->
                val track = chrome.current
                when {
                    track == null -> {
                        loadedForTrack = null
                        hide()
                    }
                    loadedForTrack != (track.title + track.artist) -> {
                        loadedForTrack = track.title + track.artist
                        lyricsLines = emptyList()
                        lyricsSynced = false
                        plainText = null
                        lastLineIndex = -1
                        show("♪ " + track.title, null)
                        val result = runCatching {
                            lyricsRepository.getLyrics(
                                title = track.title,
                                artist = track.artist,
                                durationSeconds = track.durationMs?.let { (it / 1000).toInt() },
                            )
                        }.getOrNull()
                        if (result is LyricsResult.Success && loadedForTrack == (track.title + track.artist)) {
                            lyricsSynced = result.isSynced
                            lyricsLines = result.lines
                            plainText = result.plainLyrics?.takeIf { it.isNotBlank() }
                                ?: result.lines.joinToString(separator = "\n") { it.text }
                            lastLineIndex = -1
                        }
                    }
                }
            }
        }
        scope.launch {
            musicPlayer.progressState.collect { progress ->
                if (lyricsSynced && lyricsLines.isNotEmpty()) {
                    var index = -1
                    for (i in lyricsLines.indices) {
                        if (lyricsLines[i].timeMs <= progress.positionMs) index = i else break
                    }
                    if (index != lastLineIndex) {
                        lastLineIndex = index
                        val current = lyricsLines.getOrNull(index)?.text
                        val upcoming = lyricsLines.getOrNull(index + 1)?.text
                        show(current ?: "", upcoming)
                    }
                } else if (plainText != null) {
                    show(plainText ?: "", null)
                }
            }
        }
    }

    private fun show(current: String?, next: String?) {
        val root = rootView ?: return
        lineView?.text = current.orEmpty()
        nextView?.text = next.orEmpty()
        root.alpha = 1f
    }

    private fun hide() {
        rootView?.alpha = 0f
    }

    override fun onDestroy() {
        scope.cancel()
        runCatching { windowManager?.removeView(rootView) }
        rootView = null
        lineView = null
        nextView = null
        super.onDestroy()
    }

    private companion object {
        const val TAG = "LockScreenLyrics"
    }
}
