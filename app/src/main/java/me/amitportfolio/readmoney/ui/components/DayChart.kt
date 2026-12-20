package me.amitportfolio.readmoney.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import me.amitportfolio.readmoney.core.dayName
import me.amitportfolio.readmoney.core.rupees
import me.amitportfolio.readmoney.ui.theme.Motion
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours
import me.amitportfolio.readmoney.ui.theme.rememberChange

/** One place along the ruled line. A day that has not come yet has no amount. */
data class Slot(
    val date: LocalDate,
    val spent: Long?,
    val received: Long = 0,
    /** Text under the line, or null to leave it out. */
    val label: String? = null,
    /** Spending on the same weekday before, drawn as an outline. */
    val before: Long? = null,
)

/** The days of one chart, with what decides how high they stand. */
private class Strip(val slots: List<Slot>) {
    val paired = slots.any { it.before != null }
    private val amounts = slots.flatMap { listOfNotNull(it.spent, it.before) }.filter { it > 0 }.sortedDescending()
    val highest = amounts.firstOrNull() ?: 0
    private val second = amounts.getOrNull(1) ?: 0
    val broken = !paired && amounts.size > 2 && highest > second * 5 / 2
    private val top = if (broken) second else highest

    /** The height of an amount as a part of the room above the line. */
    fun height(amount: Long?): Float = when {
        amount == null || amount <= 0 || top <= 0 -> 0f
        broken && amount == highest -> 1f
        else -> (if (broken) 0.76f else 1f) * amount / top
    }
}

/**
 * The passbook strip: days standing on one ruled line. Today is marigold, and a green tick marks a day money came in.
 * A day far above the rest is drawn broken, with its amount printed, so the other days stay readable.
 * Tap a day, or slide along the line, to read it.
 *
 * Bars grow from the line and move to their new height. Labels and printed amounts never move.
 */
@Composable
fun DayChart(slots: List<Slot>, today: LocalDate, chosen: LocalDate?, onChoose: (LocalDate?) -> Unit, modifier: Modifier = Modifier, /** The day to read before one is chosen. Today if left out. */ start: LocalDate? = null) {
    val c = colours
    val recorded = slots.filter { it.spent != null }
    val shown = recorded.find { it.date == chosen } ?: recorded.find { it.date == (start ?: today) } ?: recorded.maxByOrNull { it.spent!! } ?: return
    val isHighest = chosen == null && shown.date != today
    val heading = (if (isHighest) "Highest day, " else "") + dayName(shown.date, today)
    val strip = remember(slots) { Strip(slots) }
    val change = rememberChange(strip)
    val choice = rememberChange(chosen, Motion.feedback())
    val drawn = LocalDraw.current
    val measure = rememberTextMeasurer()
    val choose by rememberUpdatedState(onChoose)
    val current by rememberUpdatedState(chosen)
    val textScale = LocalDensity.current.fontScale.coerceAtMost(1.5f)
    val step = { by: Int ->
        val i = recorded.indexOf(shown) + by
        recorded.getOrNull(i)?.let { onChoose(it.date) } != null
    }
    val colourOf = { day: LocalDate, pick: LocalDate? ->
        when {
            pick != null -> if (day == pick) c.spend else c.previous
            day == today -> c.today
            else -> c.spend
        }
    }

    Column(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = "Spending by day"
            stateDescription = "$heading, ${rupees(shown.spent!!)}" + if (shown.received > 0) ", ${rupees(shown.received)} came in" else ""
            customActions = listOf(CustomAccessibilityAction("Earlier day") { step(-1) }, CustomAccessibilityAction("Later day") { step(1) })
        },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Words(heading, Type.labelMedium, c.textSecondary, Modifier.weight(1f))
            Words(rupees(shown.spent!!), Type.figuresSmall)
        }
        Canvas(
            Modifier.fillMaxWidth().height(144.dp * textScale.coerceAtLeast(1f)).readsAlong(slots, { x, width -> slots.getOrNull((x / (width / slots.size.toFloat())).toInt())?.takeIf { it.spent != null }?.date }, { choose(it) }) { choose(it.takeIf { day -> day != current }) },
        ) {
            val axisHeight = 28.dp.toPx() * textScale.coerceAtLeast(1f)
            val line = size.height - axisHeight
            val room = line - 22.dp.toPx() * textScale.coerceAtLeast(1f)
            val moved = change.progress
            val old = change.before
            // With as many days as before, each bar moves to its new height. Otherwise the old ones fade and new ones grow.
            val alike = old.slots.size == strip.slots.size
            val grown = drawn()
            if (!alike && moved < 1f) bars(old, line, room, { day -> colourOf(day, null) }, c.previous, 1f - moved) { _, height -> height }
            bars(strip, line, room, { day -> lerp(colourOf(day, choice.before), colourOf(day, chosen), choice.progress) }, c.previous, 1f) { i, height ->
                val from = if (!alike) 0f else old.slots[i].let { was -> old.height(if (height.second) was.before else was.spent) }
                (from + (height.first - from) * moved to height.second).let { (h, isBefore) -> Pair(h * grown, isBefore) }
            }

            val slot = size.width / slots.size
            slots.forEachIndexed { i, day ->
                val middle = slot * (i + 0.5f)
                val bar = barWidth(strip)
                val x = if (strip.paired) middle + 1.dp.toPx() else middle - bar / 2
                val amount = day.spent ?: 0
                val isBroken = strip.broken && amount == strip.highest
                if (amount > 0 && (isBroken || strip.paired)) {
                    val text = measure.measure(rupees(amount), Type.figuresAxis)
                    val at = (x + bar / 2 - text.size.width / 2f).coerceIn(0f, size.width - text.size.width)
                    val above = line - tall(strip.height(amount), room)
                    drawText(text, c.text, Offset(at, (above - text.size.height - 2.dp.toPx()).coerceAtLeast(0f)))
                }
                if (day.received > 0) drawRoundRect(c.moneyIn, Offset(x, line + 5.dp.toPx()), Size(bar, 4.dp.toPx()), CornerRadius(2.dp.toPx()))
                if (day.label != null) {
                    val text = measure.measure(day.label, Type.figuresAxis)
                    val at = (middle - text.size.width / 2f).coerceIn(0f, size.width - text.size.width)
                    drawText(text, if (day.date == today) c.text else c.textSecondary, Offset(at, line + 11.dp.toPx()))
                }
            }
            drawRect(c.strong, Offset(0f, line), Size(size.width, 1.dp.toPx()))
        }
    }
}

/** A sideways slide reads along a chart, and a tap chooses. An up or down slide is left alone, so the page still scrolls. */
fun <T : Any> Modifier.readsAlong(key: Any?, at: (x: Float, width: Int) -> T?, onSlide: (T) -> Unit, onTap: (T?) -> Unit): Modifier = pointerInput(key) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
        if (start != null) {
            at(start.position.x, size.width)?.let(onSlide)
            horizontalDrag(start.id) { change -> at(change.position.x, size.width)?.let(onSlide); change.consume() }
        } else if (currentEvent.changes.all { !it.pressed && !it.isConsumed }) {
            onTap(at(down.position.x, size.width))
        }
    }
}

private fun DrawScope.barWidth(strip: Strip): Float {
    val slot = size.width / strip.slots.size
    return when {
        strip.paired -> minOf(16.dp.toPx(), slot * 0.36f)
        // Wide windows have room for wide bars, but thin ones read better as days of one month.
        strip.slots.size > 14 -> minOf(16.dp.toPx(), slot * 0.7f)
        strip.slots.size > 7 -> minOf(16.dp.toPx(), slot * 0.6f)
        else -> minOf(24.dp.toPx(), slot * 0.6f)
    }
}

/** The smallest amounts still show. */
private fun DrawScope.tall(part: Float, room: Float): Float = if (part <= 0f) 0f else (room * part).coerceAtLeast(minOf(2.dp.toPx(), room))

/** [height] gets a bar's final height, and whether it is the outline of the earlier period, and gives what to draw now. */
private fun DrawScope.bars(strip: Strip, line: Float, room: Float, colour: (LocalDate) -> Color, outline: Color, alpha: Float, height: (Int, Pair<Float, Boolean>) -> Pair<Float, Boolean>) {
    val slot = size.width / strip.slots.size
    val bar = barWidth(strip)
    val radius = minOf(4.dp.toPx(), bar / 2)
    strip.slots.forEachIndexed { i, day ->
        val middle = slot * (i + 0.5f)
        val x = if (strip.paired) middle + 1.dp.toPx() else middle - bar / 2
        if (day.before != null) {
            val h = tall(height(i, strip.height(day.before) to true).first, room)
            val w = 1.5.dp.toPx()
            if (h > w) drawPath(column(Rect(middle - bar - 1.dp.toPx() + w / 2, line - h + w / 2, middle - 1.dp.toPx() - w / 2, line), radius), outline, alpha, Stroke(w))
        }
        val h = tall(height(i, strip.height(day.spent) to false).first, room)
        if (h <= 0f) return@forEachIndexed
        val split = 18.dp.toPx()
        val gap = 3.dp.toPx()
        if (strip.broken && day.spent == strip.highest && h > room - split) {
            drawPath(column(Rect(x, line - h, x + bar, line - room + split), radius), colour(day.date), alpha)
            drawRect(colour(day.date), Offset(x, line - room + split + gap), Size(bar, room - split - gap), alpha)
        } else {
            drawPath(column(Rect(x, line - h, x + bar, line), radius), colour(day.date), alpha)
        }
    }
}

/** A column with rounded top corners, standing flat on the line. */
private fun column(box: Rect, radius: Float): Path = Path().apply {
    val r = CornerRadius(minOf(radius, box.height / 2))
    addRoundRect(RoundRect(box, topLeft = r, topRight = r))
}

enum class KeyShape { FILLED, OUTLINED }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Legend(items: List<Triple<String, Color, KeyShape>>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for ((label, colour, shape) in items) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Key(colour, shape)
                Words(label, Type.labelSmall, colours.textSecondary)
            }
        }
    }
}

@Composable
private fun Key(colour: Color, shape: KeyShape, size: Dp = 12.dp) {
    Canvas(Modifier.size(size)) {
        val r = CornerRadius(3.dp.toPx())
        if (shape == KeyShape.FILLED) drawRoundRect(colour, cornerRadius = r)
        else 1.5.dp.toPx().let { w -> drawRoundRect(colour, Offset(w / 2, w / 2), Size(this.size.width - w, this.size.height - w), r, Stroke(w)) }
    }
}

/**
 * Parts of one whole. Every part is also listed below it, so colour is never the only guide. Tap a part to find its row.
 * It looks 16 high, but the whole 48 can be tapped.
 */
@Composable
fun ShareStrip(parts: List<Pair<Long, Color>>, label: String, modifier: Modifier = Modifier, chosen: Int? = null, onChoose: (Int?) -> Unit = {}) {
    val page = colours.surface
    val drawn = LocalDraw.current
    val change = rememberChange(parts)
    val choice = rememberChange(chosen, Motion.feedback())
    val choose by rememberUpdatedState(onChoose)
    val current by rememberUpdatedState(chosen)
    val density = LocalDensity.current
    val partAt = { x: Float, width: Int ->
        val (gap, widths) = with(density) { 2.dp.toPx() to shareWidths(parts, width.toFloat(), 2.dp.toPx(), 4.dp.toPx()) }
        var end = 0f
        widths.indexOfFirst { w -> end += w + gap; x < end }.takeIf { it >= 0 && parts[it].first > 0 }
    }
    Canvas(modifier.fillMaxWidth().height(48.dp).semantics { contentDescription = label }.readsAlong(parts, partAt, { choose(it) }) { choose(it.takeIf { part -> part != current }) }) {
        val gap = 2.dp.toPx()
        val high = 16.dp.toPx()
        val y = (size.height - high) / 2
        val now = shareWidths(parts, size.width, gap, 4.dp.toPx())
        val was = shareWidths(change.before, size.width, gap, 4.dp.toPx())
        val moved = change.progress
        val clip = Path().apply { addRoundRect(RoundRect(Rect(Offset(0f, y), Size(size.width, high)), CornerRadius(4.dp.toPx()))) }
        fun strength(i: Int, pick: Int?) = if (pick == null || pick == i) 1f else 0.4f
        clipped(clip) {
            clipRect(right = size.width * drawn()) {
                drawRect(page, Offset(0f, y), Size(size.width, high))
                var x = 0f
                parts.forEachIndexed { i, (_, colour) ->
                    val from = if (was.size == now.size) was[i] else now[i]
                    val wide = from + (now[i] - from) * moved
                    if (wide <= 0f) return@forEachIndexed
                    val alpha = strength(i, choice.before) + (strength(i, chosen) - strength(i, choice.before)) * choice.progress
                    drawRect(colour, Offset(x, y), Size(wide, high), alpha)
                    x += wide + gap
                }
            }
        }
    }
}

/** The width of every part. Small ones stay visible, at the cost of the largest. */
private fun shareWidths(parts: List<Pair<Long, Color>>, size: Float, gap: Float, smallest: Float): List<Float> {
    val total = parts.sumOf { it.first.coerceAtLeast(0) }.toFloat()
    if (total <= 0) return parts.map { 0f }
    val wide = size - gap * (parts.count { it.first > 0 } - 1)
    val widths = parts.map { if (it.first <= 0) 0f else maxOf(smallest, wide * it.first / total) }
    val most = widths.indices.maxBy { widths[it] }
    return widths.mapIndexed { i, w -> if (i == most) w - (widths.sum() - wide) else w }
}

private inline fun DrawScope.clipped(path: Path, draw: DrawScope.() -> Unit) {
    drawContext.canvas.save()
    drawContext.canvas.clipPath(path)
    draw()
    drawContext.canvas.restore()
}

/** One amount as a bar on a pale track. It grows from the left and changes its length with the amount. */
@Composable
fun Bar(amount: Long, most: Long, colour: Color = colours.spend, modifier: Modifier = Modifier) {
    val track = colours.track
    val drawn = LocalDraw.current
    val part by animateFloatAsState(if (amount > 0 && most > 0) (amount.toFloat() / most).coerceAtMost(1f) else 0f, Motion.move(), label = "bar")
    Canvas(modifier.fillMaxWidth().height(8.dp)) {
        val r = CornerRadius(4.dp.toPx())
        drawRoundRect(track, cornerRadius = r)
        val wide = size.width * part
        if (wide > 0) drawRoundRect(colour, size = Size(wide.coerceIn(minOf(4.dp.toPx(), size.width), size.width) * drawn(), size.height), cornerRadius = r)
    }
}
