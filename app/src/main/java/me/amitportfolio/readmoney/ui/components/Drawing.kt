package me.amitportfolio.readmoney.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onVisibilityChanged
import me.amitportfolio.readmoney.ui.theme.Motion

/** Which charts have been seen since the window opened. Each draws itself once and is simply there afterwards. */
class Drawn {
    private val seen = mutableSetOf<String>()
    operator fun contains(chart: String) = chart in seen
    fun add(chart: String) { seen += chart }
}

val LocalDrawn = staticCompositionLocalOf { Drawn() }

/** How much of the charts around here is drawn, from 0 to 1. Read it while drawing. */
val LocalDraw = compositionLocalOf<() -> Float> { { 1f } }

/** Draws the charts in [content] the first time they are seen. All their bars move together. Words and amounts are there from the start. */
@Composable
fun DrawOnce(chart: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val drawn = LocalDrawn.current
    val part = remember(chart) { Animatable(if (chart in drawn) 1f else 0f) }
    var seen by remember(chart) { mutableStateOf(false) }
    LaunchedEffect(chart, seen) {
        if (!seen || part.value == 1f) return@LaunchedEffect
        drawn.add(chart)
        part.animateTo(1f, Motion.draw())
    }
    CompositionLocalProvider(LocalDraw provides remember(part) { { part.value } }) {
        Column(modifier.fillMaxWidth().onVisibilityChanged(minFractionVisible = 0.1f) { if (it) seen = true }, content = content)
    }
}
