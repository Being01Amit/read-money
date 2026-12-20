package me.amitportfolio.readmoney.ui.theme

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/** The design's timings, under the same names. Nothing bounces, and nothing moves for longer than [DRAW] except loading. */
object Motion {
    const val FEEDBACK = 150
    const val MOVE = 250
    const val LEAVE = 200
    const val SCREEN = 300
    const val DRAW = 400

    fun <T> feedback(): TweenSpec<T> = tween(FEEDBACK, easing = EaseOut)
    fun <T> move(): TweenSpec<T> = tween(MOVE, easing = EaseOut)
    fun <T> leave(): TweenSpec<T> = tween(LEAVE, easing = EaseIn)
    fun <T> screen(): TweenSpec<T> = tween(SCREEN, easing = EaseOut)
    fun <T> draw(): TweenSpec<T> = tween(DRAW, easing = EaseOut)
}

/**
 * Whether Android's "Remove animations" is on. Android then finishes every change at once by itself. This is only for what
 * would otherwise run on, such as loading.
 */
val LocalCalm = staticCompositionLocalOf { false }

@Composable
fun rememberCalm(): Boolean {
    val resolver = LocalContext.current.contentResolver
    val read = { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    var calm by remember { mutableStateOf(read()) }
    DisposableEffect(resolver) {
        val watch = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { calm = read() }
        }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, watch)
        onDispose { resolver.unregisterContentObserver(watch) }
    }
    return calm
}

/** A value and the one it replaced. Right after a change, [progress] runs from 0 to 1. */
class Change<T>(first: T) {
    var now: T = first
        private set
    var before: T = first
        private set
    internal val moving = Animatable(1f)
    internal var isNew = false

    /** Read it while drawing, so only the drawing is repeated. */
    val progress: Float get() = if (isNew) 0f else moving.value

    internal fun to(value: T) {
        if (value == now) return
        before = now
        now = value
        isNew = true
    }
}

@Composable
fun <T> rememberChange(value: T, spec: TweenSpec<Float> = Motion.move()): Change<T> {
    val change = remember { Change(value) }
    // Set at once, so the first frame after a change still shows how things were.
    change.to(value)
    LaunchedEffect(value) {
        if (!change.isNew) return@LaunchedEffect
        change.moving.snapTo(0f)
        change.isNew = false
        change.moving.animateTo(1f, spec)
    }
    return change
}