package me.amitportfolio.readmoney.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.ZoneId
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.core.Group
import me.amitportfolio.readmoney.core.PaidWith
import me.amitportfolio.readmoney.core.PaymentLine
import me.amitportfolio.readmoney.core.PaymentStatus
import me.amitportfolio.readmoney.core.PaymentType
import me.amitportfolio.readmoney.core.money
import me.amitportfolio.readmoney.core.payments
import me.amitportfolio.readmoney.core.rupees
import me.amitportfolio.readmoney.core.shortDay
import me.amitportfolio.readmoney.core.timeName
import me.amitportfolio.readmoney.ui.theme.Motion
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours

fun timeOf(line: PaymentLine): String = line.occurredAt.atZone(ZoneId.systemDefault()).toLocalTime().let(::timeName)

/** The second line of a payment, such as "14:10, Kotak card, Google Pay". */
fun detailOf(line: PaymentLine, today: LocalDate, withDay: Boolean, withAccount: Boolean): String {
    val first = if (withDay) shortDay(line.localDate, today) else timeOf(line)
    val text = when (line.type) {
        PaymentType.TRANSFER -> listOfNotNull(
            first, line.accountName?.let { from -> "from $from" + line.counterAccountName?.let { " to $it" }.orEmpty() } ?: line.counterAccountName?.let { "to $it" },
        ).joinToString(", ") + ". Not spending"
        PaymentType.REFUND -> first + ", refund" + line.accountName?.let { " to $it" }.orEmpty()
        else -> listOfNotNull(first, line.accountName.takeIf { withAccount }, line.paidWith.label.takeIf { line.paidWith != PaidWith.NO_APP && line.paidWith != PaidWith.UNKNOWN }).joinToString(", ")
    }
    return text + line.note?.let { ". $it" }.orEmpty()
}

fun titleOf(line: PaymentLine): String = line.merchantName ?: when (line.type) {
    PaymentType.TRANSFER -> line.counterAccountName?.let { "Moved to $it" } ?: "Moved between accounts"
    PaymentType.INCOME -> line.categoryName ?: "Money received"
    PaymentType.REFUND -> "Refund"
    PaymentType.EXPENSE -> line.categoryName?.takeIf { it != "Uncategorised" } ?: "Payment"
}

@DrawableRes
fun iconOf(line: PaymentLine): Int = when (line.type) {
    PaymentType.TRANSFER -> R.drawable.ic_transfer
    PaymentType.REFUND -> R.drawable.ic_refund
    PaymentType.INCOME -> R.drawable.ic_income
    PaymentType.EXPENSE -> categoryIcon(line.categoryIcon)
}

fun amountOf(line: PaymentLine): String = when (line.type) {
    PaymentType.INCOME, PaymentType.REFUND -> "+" + money(line.amountMinor, line.currencyCode)
    else -> money(line.amountMinor, line.currencyCode)
}

@Composable
fun amountColour(type: PaymentType): Color = when (type) {
    PaymentType.INCOME, PaymentType.REFUND -> colours.textIn
    PaymentType.TRANSFER -> colours.textSecondary
    PaymentType.EXPENSE -> colours.text
}

@Composable
fun PaymentRow(line: PaymentLine, today: LocalDate, onClick: () -> Unit, withDay: Boolean = false, withAccount: Boolean = true, detail: String? = null, chosen: Boolean = false, /** Gives the bank and the app their own columns. */ columns: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().chosen(chosen).clickable(onClick = onClick).heightIn(min = 68.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryIcon(iconOf(line))
        Column(Modifier.weight(1f)) {
            Words(titleOf(line), Type.bodyStrong, lines = 2)
            val plain = columns && line.type != PaymentType.TRANSFER && line.type != PaymentType.REFUND
            Words(detail ?: if (plain) listOfNotNull(if (withDay) shortDay(line.localDate, today) else timeOf(line), line.note).joinToString(". ") else detailOf(line, today, withDay, withAccount), Type.bodySmall, colours.textSecondary, lines = 2)
        }
        if (columns) {
            val has = line.type != PaymentType.TRANSFER && line.type != PaymentType.REFUND
            Words(line.accountName.orEmpty().takeIf { has }.orEmpty(), Type.bodySmall, colours.textSecondary, Modifier.width(112.dp), lines = 2)
            Words(line.paidWith.label.takeIf { has && line.paidWith != PaidWith.NO_APP && line.paidWith != PaidWith.UNKNOWN }.orEmpty(), Type.bodySmall, colours.textSecondary, Modifier.width(104.dp), lines = 2)
        }
        // A fixed width keeps the columns beside it in line.
        Column(if (columns) Modifier.widthIn(min = 104.dp) else Modifier, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Words(amountOf(line), Type.figuresRow, amountColour(line.type), lines = 1)
            if (line.status == PaymentStatus.NEEDS_REVIEW) Tag("Needs review")
            if (line.status == PaymentStatus.HELD) Tag("On hold")
        }
    }
}

/** Marks the row whose details are shown beside the list, for the eye and for a screen reader. */
@Composable
fun Modifier.chosen(chosen: Boolean): Modifier {
    val fill by animateColorAsState(if (chosen) colours.selected else Color.Transparent, Motion.feedback(), label = "chosen")
    return background(fill).then(if (chosen) Modifier.semantics { selected = true } else Modifier)
}

/** Lists rows with a thin line between them that starts under the text. */
@Composable
fun <T> Ruled(items: List<T>, start: Dp = 68.dp, row: @Composable (T) -> Unit) {
    items.forEachIndexed { i, item ->
        if (i > 0) Rule(start)
        row(item)
    }
}

@Composable
fun DayHeader(text: String, total: String?) {
    Row(Modifier.fillMaxWidth().background(colours.page).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp).semantics(mergeDescendants = true) { heading() }, verticalAlignment = Alignment.CenterVertically) {
        Words(text, Type.labelMedium, colours.textSecondary, Modifier.weight(1f))
        if (total != null) Words(total, Type.figuresSmall, colours.textSecondary)
    }
}

/** A row that shows something and may open it. */
@Composable
fun ListItem(@DrawableRes icon: Int, title: String, detail: String? = null, value: String? = null, chosen: Boolean = false, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().chosen(chosen).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier.semantics(mergeDescendants = true) {})
            .heightIn(min = if (detail == null) 64.dp else 68.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(icon, colours.textSecondary)
        Column(Modifier.weight(1f)) {
            Words(title, Type.bodyStrong)
            if (detail != null) Words(detail, Type.bodySmall, colours.textSecondary)
        }
        if (value != null) Words(value, Type.bodyLarge, colours.textSecondary)
        if (onClick != null) Glyph(R.drawable.ic_next, colours.textSecondary, 20.dp)
    }
}

/** A choice in a sheet: tick boxes for many, circles for one. */
@Composable
fun ChoiceRow(text: String, selected: Boolean, onClick: () -> Unit, many: Boolean, count: Int? = null, detail: String? = null) {
    val c = colours
    Row(
        Modifier.fillMaxWidth()
            .then(if (many) Modifier.toggleable(selected, role = Role.Checkbox) { onClick() } else Modifier.selectable(selected, role = Role.RadioButton, onClick = onClick))
            .heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (many) {
            val shape = RoundedCornerShape(4.dp)
            Box(Modifier.size(20.dp).clip(shape).then(if (selected) Modifier.background(c.ink) else Modifier.border(2.dp, c.strong, shape)), contentAlignment = Alignment.Center) {
                if (selected) Glyph(R.drawable.ic_check, c.onInk, 16.dp)
            }
        } else {
            Box(Modifier.size(20.dp).border(2.dp, if (selected) c.ink else c.strong, CircleShape), contentAlignment = Alignment.Center) {
                if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(c.ink))
            }
        }
        Column(Modifier.weight(1f)) {
            Words(text, Type.bodyLarge)
            if (detail != null) Words(detail, Type.bodySmall, c.textSecondary)
        }
        if (count != null) Words(count.toString(), Type.figuresSmall, c.textSecondary)
    }
}

@Composable
fun MoneyFigure(label: String, amount: String, colour: Color = colours.text, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Words(label, Type.bodySmall, colours.textSecondary)
        Words(amount, Type.amountLarge, colour)
    }
}

/** A category with its amount as a bar. [most] is the largest amount on screen, so the bars compare. */
@Composable
fun CategoryRow(group: Group, most: Long, onClick: () -> Unit, expanded: Boolean? = null, more: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().clickable(onClickLabel = expanded?.let { if (it) "Close" else "Open" }, onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CategoryIcon(categoryIcon(group.icon))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Words(group.name, Type.bodyStrong, modifier = Modifier.weight(1f))
                Words(rupees(group.spent), Type.figuresRow)
                if (expanded != null) Turning(expanded, 20.dp)
            }
            Bar(group.spent, most)
            Words(payments(group.payments) + if (group.share > 0) ", ${group.share}% of spending" else "", Type.bodySmall, colours.textSecondary)
            more()
        }
    }
}

/** An arrow that turns when what it belongs to opens. */
@Composable
fun Turning(open: Boolean, size: Dp = 24.dp) {
    val turn by animateFloatAsState(if (open) 180f else 0f, Motion.move(), label = "arrow")
    Box(Modifier.graphicsLayer { rotationZ = turn }) { Glyph(R.drawable.ic_expand, colours.textSecondary, size) }
}

/** A label, a bar and a value on one line. Inside a row that can be tapped, it is read as [part] of that row. */
@Composable
fun BarLine(label: String, amount: Long, most: Long, value: String, colour: Color = colours.spend, valueColour: Color = colours.text, labelWidth: Dp = 64.dp, valueWidth: Dp = 64.dp, part: Boolean = false) {
    Row(Modifier.fillMaxWidth().then(if (part) Modifier else Modifier.semantics(mergeDescendants = true) {}), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Words(label, Type.labelSmall, colours.textSecondary, Modifier.widthIn(min = labelWidth))
        Bar(amount, most, colour, Modifier.weight(1f))
        Words(value, Type.figuresSmall, valueColour, Modifier.widthIn(min = valueWidth), align = TextAlign.End)
    }
}
