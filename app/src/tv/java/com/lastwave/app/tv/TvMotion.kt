package com.lastwave.app.tv

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * Motion tokens for the TV experience. Three spring presets cover every
 * transition on the 10-foot screen: remote-focus changes snap, navigation
 * and bars move smoothly, and screen-level reveals stay gentle.
 */
enum class TvSpringPreset(val stiffness: Float, val dampingRatio: Float) {
    /** Remote-focus state changes on buttons, cards and pills. */
    SNAPPY(400f, 0.65f),

    /** Tabs, pills, progress and navigation motion. */
    SMOOTH(200f, 0.75f),

    /** Screen transitions, backdrops and large surface shifts. */
    GENTLE(120f, 0.85f),
}

enum class TvDuration(val millis: Int) {
    FAST(100),
    NORMAL(150),
    SLOW(200),
    REVEAL(400),
    CANVAS_TINT(900),
}

fun <T> tvSpring(
    preset: TvSpringPreset = TvSpringPreset.SMOOTH,
    visibilityThreshold: T? = null,
): SpringSpec<T> = spring(
    dampingRatio = preset.dampingRatio,
    stiffness = preset.stiffness,
    visibilityThreshold = visibilityThreshold,
)

fun <T> tvTween(
    duration: TvDuration = TvDuration.NORMAL,
    easing: Easing = FastOutSlowInEasing,
): TweenSpec<T> = tween(
    durationMillis = duration.millis,
    easing = easing,
)
