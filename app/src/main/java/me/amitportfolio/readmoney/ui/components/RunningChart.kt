package me.amitportfolio.readmoney.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import me.amitportfolio.readmoney.core.RunningTotal
import me.amitportfolio.readmoney.core.runningText
import me.amitportfolio.readmoney.core.rupees
import me.amitportfolio.readmoney.core.shortDay
import me.amitportfolio.readmoney.ui.theme.Motion
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours
import me.amitportfolio.readmoney.ui.theme.rememberChange

/**
 * This month's spending adding up, beside the month before. The lines rise in steps, because money is spent on days: a slope
 * would show amounts that never existed. A solid and a dashed line also differ without colour, and each is named at its end.
 */
@Composable
fun RunningChart(total: RunningTotal, isCurrent: Boolean, today: LocalDate, chosen: LocalDate?, onChoose: (LocalDate?) -> Unit) {
    val c = colours
    val last = total.now.lastIndex
    val place = chosen?.let { (it.toEpochDay() - total.from.toEpochDay()).toInt() }?.takeIf { it in 0..last }
    val shown = place ?: last
    val text = runningText(total, shown, today)
    val scale = LocalDensity.current.fontScale
    val choose by rememberUpdatedState(onChoose)
    val current by rememberUpdatedState(place)
    val day = { i: Int -> total.from.plusDays(i.toLong()) }
    val step = { by: Int -> (shown + by).takeIf { it in 0..last }?.let { choose(day(it)) } != null }
    Column(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = "Spending added up"
            stateDescription = text
            customActions = listOf(CustomAccessibilityAction("Earlier day") { step(-1) }, CustomAccessibilityAction("Later day") { step(1) })
        },
    ) {
        Words(text, Type.labelMedium, c.textSecondary)
        if (scale >= 1.8f) Table(total, isCurrent, today) else {
            val change = rememberChange(total)
            val drawn = LocalDraw.current
            val marker by animateFloatAsState(shown.toFloat(), Motion.move(), label = "marker")
            val measure = rememberTextMeasurer()
            val days = maxOf(total.before.size, total.now.size)
            val textScale = scale.coerceIn(1f, 1.5f)
            Canvas(
                Modifier.fillMaxWidth().height(144.dp * textScale)
                    .readsAlong(total, { x, width -> (x / (width / days.toFloat())).toInt().takeIf { it in 0..last } }, { choose(day(it)) }) { i -> choose(i?.takeIf { it != current }?.let(day)) },
            ) {
                val line = size.height - 28.dp.toPx() * textScale
                val room = line - 22.dp.toPx() * textScale
                fun high(amount: Long, most: Long) = if (most <= 0) line else line - room * (amount.coerceAtLeast(0).toFloat() / most)
                fun steps(amounts: List<Long>, most: Long, slot: Float) = Path().apply {
                    moveTo(0f, line)
                    amounts.forEachIndexed { i, amount -> lineTo(slot * i, high(amount, most)); lineTo(slot * (i + 1), high(amount, most)) }
                }
                fun both(t: RunningTotal, alpha: Float) {
                    val slot = size.width / maxOf(t.before.size, t.now.size)
                    drawPath(steps(t.before, t.most, slot), c.previous, alpha, Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))))
                    drawPath(steps(t.now, t.most, slot), c.spend, alpha, Stroke(2.5.dp.toPx()))
                }
                val moved = change.progress
                clipRect(right = size.width * drawn()) {
                    if (moved < 1f) both(change.before, 1f - moved)
                    both(total, moved)
                }
                drawRect(c.strong, Offset(0f, line), Size(size.width, 1.dp.toPx()))

                val slot = size.width / days
                for (i in 0 until days step 7) {
                    val label = measure.measure(day(i).dayOfMonth.toString(), Type.figuresAxis)
                    drawText(label, c.textSecondary, Offset((slot * (i + 0.5f) - label.size.width / 2f).coerceIn(0f, size.width - label.size.width), line + 11.dp.toPx()))
                }

                // Each line is named above its end. The earlier month moves below when the two would touch.
                val now = measure.measure(if (isCurrent) "This month" else "That month", Type.labelSmall)
                val then = measure.measure(if (isCurrent) "Last month" else "Month before", Type.labelSmall)
                val gap = 4.dp.toPx()
                fun box(width: Int, height: Int, end: Float, top: Float) = Rect(Offset((end - width).coerceAtLeast(0f), top.coerceIn(0f, (line - height).coerceAtLeast(0f))), Size(width.toFloat(), height.toFloat()))
                val nowBox = box(now.size.width, now.size.height, slot * total.now.size, high(total.now.last(), total.most) - now.size.height - gap)
                val thenEnd = slot * total.before.size
                val thenHigh = high(total.before.last(), total.most)
                val above = box(then.size.width, then.size.height, thenEnd, thenHigh - then.size.height - gap)
                val thenBox = if (above.overlaps(nowBox)) box(then.size.width, then.size.height, thenEnd, maxOf(thenHigh, nowBox.bottom) + gap) else above
                drawText(now, c.textInk, nowBox.topLeft)
                drawText(then, c.textSecondary, thenBox.topLeft)

                if (place != null) {
                    val x = slot * (marker + 0.5f)
                    drawLine(c.strong, Offset(x, 0f), Offset(x, line), 1.dp.toPx())
                    drawCircle(c.previous, 4.dp.toPx(), Offset(x, high(total.before[total.dayBefore(place)], total.most)))
                    drawCircle(c.surface, 6.dp.toPx(), Offset(x, high(total.now[place], total.most)))
                    drawCircle(c.spend, 4.5.dp.toPx(), Offset(x, high(total.now[place], total.most)))
                }
            }
        }
    }
}

/** With very large text, the same amounts every fifth day and on the last one. */
@Composable
private fun Table(total: RunningTotal, isCurrent: Boolean, today: LocalDate) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Words("Up to", Type.labelSmall, colours.textSecondary, Modifier.weight(0.6f))
        Words(if (isCurrent) "This month" else "That month", Type.labelSmall, colours.textSecondary, Modifier.weight(1f), align = TextAlign.End)
        Words(if (isCurrent) "Last month" else "Month before", Type.labelSmall, colours.textSecondary, Modifier.weight(1f), align = TextAlign.End)
    }
    for (i in total.now.indices.filter { it % 5 == 4 || it == total.now.lastIndex }) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Words(shortDay(total.from.plusDays(i.toLong()), today), Type.labelMedium, colours.textSecondary, Modifier.weight(0.6f))
            Words(rupees(total.now[i]), Type.figuresSmall, modifier = Modifier.weight(1f), align = TextAlign.End)
            Words(rupees(total.before[total.dayBefore(i)]), Type.figuresSmall, colours.textSecondary, Modifier.weight(1f), align = TextAlign.End)
        }
    }
}
