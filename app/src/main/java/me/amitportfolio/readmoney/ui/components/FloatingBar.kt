package me.amitportfolio.readmoney.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.ui.LocalWindow
import me.amitportfolio.readmoney.ui.theme.Motion
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours

/** The height of the floating bar and of the button beside it. */
val BAR_HEIGHT = 60.dp

/** Space beside the bar, and beside a message above it. */
val BAR_MARGIN = 12.dp

/** The tabs on a pill above the page, with Add payment beside it. [below] is the space under it, with the system bar. */
@Composable
fun FloatingBar(items: List<TabItem>, selected: Int, onSelect: (Int) -> Unit, onAdd: () -> Unit, below: Dp, modifier: Modifier = Modifier) {
    val c = colours
    // The narrowest screens need the room for the names.
    val narrow = LocalWindow.current.width < 360.dp
    Box(
        // Rows that pass underneath fade into the page, so they do not clutter the bar.
        modifier.fillMaxWidth().background(Brush.verticalGradient(0f to c.page.copy(alpha = 0f), 0.65f to c.page)).padding(top = 24.dp, bottom = below),
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.widthIn(max = 480.dp).padding(horizontal = if (narrow) 8.dp else BAR_MARGIN).height(BAR_HEIGHT), horizontalArrangement = Arrangement.spacedBy(if (narrow) 6.dp else 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Pill(items, selected, onSelect, Modifier.weight(1f))
            Box(
                Modifier.size(if (narrow) 52.dp else BAR_HEIGHT).shadow(6.dp, CircleShape).clip(CircleShape).background(c.ink).clickable(role = Role.Button, onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) { Glyph(R.drawable.ic_add, c.onInk, label = "Add payment") }
        }
    }
}

/**
 * Each tab is as wide as its name, plus an equal share of what is left. Equal widths would cut the longest name on a small
 * phone. A short name still gets [least], so it is easy to tap, and the others share the rest.
 */
fun tabWidths(names: List<Float>, room: Float, least: Float): List<Float> {
    val short = mutableSetOf<Int>()
    while (true) {
        val others = names.indices - short
        if (others.isEmpty()) return names.map { room / names.size }
        val spare = (room - short.size * least - others.sumOf { names[it].toDouble() }.toFloat()) / others.size
        val more = others.filter { names[it] + spare < least }
        if (more.isEmpty()) return names.mapIndexed { i, name -> if (i in short) least else name + spare }
        short += more
    }
}

@Composable
private fun Pill(items: List<TabItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier) {
    val c = colours
    // All four names must stay whole. On the narrowest screens they only fit at their normal size.
    val mostScale = if (LocalWindow.current.width < 360.dp) 1f else 1.2f
    val place by animateFloatAsState(selected.toFloat(), Motion.move(), label = "tab")
    // Where each tab starts and ends, for the highlight that slides between them.
    var edges by remember { mutableStateOf(emptyList<Pair<Float, Float>>()) }
    Layout(
        {
            items.forEachIndexed { i, item ->
                val on = i == selected
                val ink by animateColorAsState(if (on) c.textInk else c.textSecondary, Motion.feedback(), label = "tab text")
                Column(
                    Modifier.clip(CircleShape).selectable(on, role = Role.Tab) { onSelect(i) }.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
                ) {
                    Glyph(item.icon, ink)
                    ScaleAtMost(mostScale) { Words(item.label, Type.labelSmall, ink, align = TextAlign.Center, lines = 1) }
                }
            }
        },
        modifier.shadow(6.dp, CircleShape).clip(CircleShape).background(c.surface).border(1.dp, c.rule, CircleShape)
            // A tap on the edge of the bar must not reach what is under it.
            .pointerInput(Unit) { detectTapGestures {} }
            .padding(4.dp).selectableGroup()
            .drawBehind {
                if (edges.isEmpty()) return@drawBehind
                val (fromLeft, fromRight) = edges[floor(place).toInt().coerceIn(edges.indices)]
                val (toLeft, toRight) = edges[ceil(place).toInt().coerceIn(edges.indices)]
                val part = place - floor(place)
                val left = fromLeft + (toLeft - fromLeft) * part
                val right = fromRight + (toRight - fromRight) * part
                drawRoundRect(c.selected, Offset(left, 0f), Size(right - left, size.height), CornerRadius(size.height / 2))
            },
    ) { tabs, room ->
        val widths = tabWidths(tabs.map { it.maxIntrinsicWidth(room.maxHeight).toFloat() }, room.maxWidth.toFloat(), 48.dp.toPx())
        var end = 0f
        val ends = widths.map { end += it; end.roundToInt() }
        val starts = listOf(0) + ends.dropLast(1)
        val placed = tabs.mapIndexed { i, tab -> tab.measure(Constraints.fixed((ends[i] - starts[i]).coerceAtLeast(0), room.maxHeight)) }
        layout(room.maxWidth, room.maxHeight) {
            placed.forEachIndexed { i, tab -> tab.placeRelative(starts[i], 0) }
            val wide = room.maxWidth.toFloat()
            edges = starts.zip(ends) { a, b -> if (layoutDirection == LayoutDirection.Rtl) wide - b to wide - a else a.toFloat() to b.toFloat() }
        }
    }
}
