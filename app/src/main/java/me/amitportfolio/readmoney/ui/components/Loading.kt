package me.amitportfolio.readmoney.ui.components

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.amitportfolio.readmoney.ReadMoneyApp
import me.amitportfolio.readmoney.alerts.checkMessage
import me.amitportfolio.readmoney.ui.theme.LocalCalm
import me.amitportfolio.readmoney.ui.theme.Motion
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours

/** Most things open faster than this, and then nothing is shown in between. */
private const val PATIENCE = 300L
/** What is shown stays at least this long, so it never flashes. */
private const val AT_LEAST = 400L

/** Shows [skeleton] when [value] takes a while, and fades the content in after it. */
@Composable
fun <T : Any> Loaded(value: T?, skeleton: @Composable () -> Unit, content: @Composable (T) -> Unit) {
    var waiting by remember { mutableStateOf(false) }
    val since = remember { longArrayOf(0) }
    val shown = remember { Animatable(1f) }
    val missing = value == null
    LaunchedEffect(missing) {
        if (missing) {
            delay(PATIENCE)
            since[0] = SystemClock.uptimeMillis()
            waiting = true
        } else if (waiting) {
            delay((AT_LEAST - (SystemClock.uptimeMillis() - since[0])).coerceIn(0, AT_LEAST))
            shown.snapTo(0f)
            waiting = false
            shown.animateTo(1f, Motion.feedback())
        }
    }
    when {
        waiting -> Pulsing(skeleton)
        value != null -> Box(Modifier.graphicsLayer { alpha = shown.value }) { content(value) }
    }
}

/** The app's own sign that it is busy: a passbook page whose three lines fill one after another. [part] fills them by hand instead. */
@Composable
fun LoadingIcon(size: Dp, modifier: Modifier = Modifier, colour: Color = colours.ink, last: Color = colours.today, part: (() -> Float)? = null) {
    val calm = LocalCalm.current
    val filled: () -> Float = part ?: if (calm) { { 1f } } else {
        val turn = rememberInfiniteTransition(label = "loading")
        // 1.2 seconds to fill, then a pause of 0.4.
        val at by turn.animateFloat(0f, 4f / 3, infiniteRepeatable(tween(1_600, easing = LinearEasing)), label = "lines");
        { at.coerceAtMost(1f) }
    }
    Canvas(modifier.size(size)) {
        val unit = this.size.width / 24
        drawRoundRect(colour, Offset(4 * unit, 2 * unit), Size(16 * unit, 20 * unit), CornerRadius(3 * unit), Stroke(2 * unit))
        val full = 8 * unit
        for (i in 0..2) {
            val y = (7.5f + 4.5f * i) * unit
            drawLine(colour.copy(alpha = 0.25f), Offset(8 * unit, y), Offset(8 * unit + full, y), 1.6f * unit)
            val length = full * (filled() * 3 - i).coerceIn(0f, 1f)
            if (length > 0) drawLine(if (i == 2) last else colour, Offset(8 * unit, y), Offset(8 * unit + length, y), 1.6f * unit)
        }
    }
}

/** Shown while the stored payments open, if that takes a moment. */
@Composable
fun BoxScope.OpeningMark() {
    var late by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(PATIENCE); late = true }
    if (!late) return
    Column(Modifier.align(Alignment.Center).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        LoadingIcon(64.dp)
        Words("Opening your payments", Type.bodyLarge, colours.textSecondary)
    }
}

// Skeletons. Every block has the size and place of what comes, so nothing jumps.

private val LocalPulse = compositionLocalOf<() -> Float> { { 0f } }

/** Lets all blocks fade together between two tones, 1.2 seconds each way. */
@Composable
fun Pulsing(content: @Composable () -> Unit) {
    val pulse: () -> Float = if (LocalCalm.current) { { 0f } } else {
        val turn = rememberInfiniteTransition(label = "skeleton")
        val at by turn.animateFloat(0f, 1f, infiniteRepeatable(tween(1_200, easing = EaseInOut), RepeatMode.Reverse), label = "tone");
        { at }
    }
    CompositionLocalProvider(LocalPulse provides pulse) { Box(Modifier.semantics { contentDescription = "Loading" }) { Column { content() } } }
}

@Composable
private fun Block(modifier: Modifier, round: Dp = 4.dp) {
    val pulse = LocalPulse.current
    val (dim, bright) = colours.sunken to colours.selected
    Box(modifier.clip(RoundedCornerShape(round)).drawBehind { drawRect(lerp(dim, bright, pulse())) })
}

/** One line of text in [style], as high as the real line. */
@Composable
private fun Line(width: Dp, style: TextStyle, modifier: Modifier = Modifier) {
    val height = with(LocalDensity.current) { style.lineHeight.toDp() }
    Box(modifier.height(height), contentAlignment = Alignment.CenterStart) { Block(Modifier.widthIn(max = width).fillMaxWidth().height(height * 0.6f)) }
}

/** The same height as [DayChart]: its heading line and its drawing. */
@Composable
private fun ChartBlock() {
    val scale = LocalDensity.current.fontScale.coerceIn(1f, 1.5f)
    Column(Modifier.fillMaxWidth()) {
        Row { Line(140.dp, Type.labelMedium, Modifier.weight(1f)); Line(56.dp, Type.figuresSmall, Modifier.width(56.dp)) }
        Block(Modifier.fillMaxWidth().height(144.dp * scale).padding(top = 8.dp), 8.dp)
    }
}

@Composable
private fun Total() = Column { Line(130.dp, Type.bodySmall); Line(180.dp, Type.amountHero); Line(220.dp, Type.bodySmall) }

/** Rows to come, on a screen that has no skeleton of its own. */
@Composable
fun LoadingRows(count: Int = 5) = Loaded<Unit>(null, { RowBlocks(count) }) {}

@Composable
fun RowBlocks(count: Int) {
    Panel {
        repeat(count) { i ->
            if (i > 0) Rule(68.dp)
            Row(Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Block(Modifier.size(40.dp), 12.dp)
                Column(Modifier.weight(1f)) { Line(140.dp, Type.bodyStrong); Line(190.dp, Type.bodySmall) }
                Line(56.dp, Type.figuresRow, Modifier.width(56.dp))
            }
        }
    }
}

@Composable
private fun Title(width: Dp) = Line(width, Type.titleSection, Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp))

@Composable
fun FiguresSkeleton(withPairs: Boolean) {
    Panel {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Total()
            ChartBlock()
            Line(240.dp, Type.labelSmall)
            if (withPairs) {
                Rule()
                Row { repeat(2) { Column(Modifier.weight(1f)) { Line(70.dp, Type.bodySmall); Line(110.dp, Type.amountLarge) } } }
            }
        }
    }
}

@Composable
fun RecentSkeleton() {
    Title(150.dp)
    RowBlocks(4)
}

@Composable
fun TodayAndWeekSkeleton() {
    Gap(12.dp)
    Panel { Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) { repeat(2) { Column(Modifier.weight(1f)) { Line(60.dp, Type.bodySmall); Line(90.dp, Type.titleScreen); Line(120.dp, Type.bodySmall) } } } }
}

/** The choice of direction and the filter chips above the list. */
@Composable
fun FiltersSkeleton() {
    Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp)) {
        Block(Modifier.fillMaxWidth().height(48.dp), 24.dp)
        Row(Modifier.padding(top = 14.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { for (wide in listOf(92, 70, 64, 72)) Block(Modifier.size(wide.dp, 36.dp), 18.dp) }
    }
}

/** A heading and rows with bars, as under Reports and Accounts. */
@Composable
fun BarsSkeleton(rows: Int, bars: Int) {
    Title(170.dp)
    Panel {
        repeat(rows) { i ->
            if (i > 0) Rule(60.dp)
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Block(Modifier.size(32.dp), 8.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Line(130.dp, Type.bodyStrong)
                    repeat(bars) { Box(Modifier.height(20.dp).fillMaxWidth(), contentAlignment = Alignment.Center) { Block(Modifier.fillMaxWidth().height(8.dp)) } }
                }
            }
        }
    }
}

/** The line with the period and its two arrows. */
@Composable
fun StepperSkeleton() = Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) { Block(Modifier.size(170.dp, 14.dp)) }

@Composable
fun AccountsSkeleton() {
    Panel {
        repeat(2) { i ->
            if (i > 0) Rule(60.dp)
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Block(Modifier.size(32.dp), 8.dp)
                Line(190.dp, Type.bodyStrong)
            }
        }
    }
    BarsSkeleton(4, 2)
}

@Composable
fun PaymentSkeleton() {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp)) { Line(140.dp, Type.titleSection); Line(150.dp, Type.amountHero); Line(210.dp, Type.bodyLarge) }
    Panel {
        repeat(5) { i ->
            if (i > 0) Rule(56.dp)
            Row(Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Block(Modifier.size(24.dp))
                Column { Line(150.dp, Type.bodyStrong); Line(80.dp, Type.bodySmall) }
            }
        }
    }
}

/**
 * Pull down to look for payments that were missed, in the alerts on screen and in bank texts. The app has no internet, so
 * there is nothing else to fetch.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PullToCheck(content: @Composable BoxScope.() -> Unit) {
    val app = LocalContext.current.applicationContext as ReadMoneyApp
    val messages = LocalMessages.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val state = rememberPullToRefreshState()
    val check by rememberUpdatedState {
        busy = true
        scope.launch {
            val from = SystemClock.uptimeMillis()
            val added = runCatching { app.checkForMissed() }
            delay((AT_LEAST - (SystemClock.uptimeMillis() - from)).coerceIn(0, AT_LEAST))
            busy = false
            messages.show(if (added.isFailure) "Could not check for missed payments" else checkMessage(added.getOrNull()))
        }
        Unit
    }
    PullToRefreshBox(
        busy, { check() }, Modifier.fillMaxSize(), state,
        indicator = {
            val pulled = { state.distanceFraction.coerceIn(0f, 1.4f) }
            Box(
                Modifier.align(Alignment.TopCenter).graphicsLayer { translationY = (pulled() * 64 - 48).dp.toPx(); alpha = (pulled() * 2).coerceAtMost(1f) }
                    .size(44.dp).shadow(4.dp, CircleShape).background(colours.surface, CircleShape),
                contentAlignment = Alignment.Center,
            ) { LoadingIcon(24.dp, Modifier.semantics { if (busy) contentDescription = "Checking for missed payments" }, part = if (busy) null else pulled) }
        },
        content = content,
    )
}
