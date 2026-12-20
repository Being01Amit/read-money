package me.amitportfolio.readmoney.ui.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.Session
import me.amitportfolio.readmoney.core.CalendarRules
import me.amitportfolio.readmoney.core.Period
import me.amitportfolio.readmoney.core.PeriodKind
import me.amitportfolio.readmoney.core.Report
import me.amitportfolio.readmoney.core.ReportRange
import me.amitportfolio.readmoney.core.dayName
import me.amitportfolio.readmoney.core.payments
import me.amitportfolio.readmoney.core.periodName
import me.amitportfolio.readmoney.core.rupees
import me.amitportfolio.readmoney.ui.LocalNavigator
import me.amitportfolio.readmoney.ui.Screen
import me.amitportfolio.readmoney.ui.components.Glyph
import me.amitportfolio.readmoney.ui.components.IconAction
import me.amitportfolio.readmoney.ui.components.Rounded
import me.amitportfolio.readmoney.ui.components.TextAction
import me.amitportfolio.readmoney.ui.components.Words
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours

/** A chosen period together with what it was worked out from. */
data class PeriodView(val range: ReportRange, val today: LocalDate, val rules: CalendarRules)

/** The period choice shared by Reports and Accounts. Each keeps its own. */
class PeriodChooser(session: Session) {
    private data class Choice(val kind: PeriodKind = PeriodKind.MONTH, /** Null follows today. */ val day: LocalDate? = null, val custom: Period? = null)

    private val choice = MutableStateFlow(Choice())

    val view: Flow<PeriodView> = combine(choice, session.repository.days(), session.settings.choices) { c, today, choices ->
        val rules = choices.calendar
        val range = if (c.kind == PeriodKind.CUSTOM && c.custom != null) rules.custom(c.custom, today) else rules.range(c.kind, c.day ?: today, today)
        PeriodView(range, today, rules)
    }

    fun setKind(kind: PeriodKind) {
        choice.value = Choice(kind)
    }

    fun setCustom(period: Period) {
        choice.value = Choice(PeriodKind.CUSTOM, custom = period)
    }

    fun showDay(day: LocalDate) {
        choice.value = Choice(PeriodKind.DAY, day)
    }

    fun earlier(view: PeriodView) = move(view.rules.earlier(view.range, view.today), view.today)
    fun later(view: PeriodView) = move(view.rules.later(view.range, view.today), view.today)

    private fun move(range: ReportRange, today: LocalDate) {
        choice.value = when {
            range.kind == PeriodKind.CUSTOM -> Choice(PeriodKind.CUSTOM, custom = range.full)
            today in range.full -> Choice(range.kind)
            else -> Choice(range.kind, range.full.from)
        }
    }
}

/** Works out which kind of period two dates are, so a page opened from a report compares the same way. */
fun CalendarRules.rangeFor(from: String?, to: String?, today: LocalDate): ReportRange {
    if (from == null || to == null) return range(PeriodKind.MONTH, today, today)
    val period = Period(LocalDate.parse(from), LocalDate.parse(to))
    return listOf(PeriodKind.DAY, PeriodKind.WEEK, PeriodKind.MONTH).map { range(it, period.from, today) }.find { it.full == period } ?: custom(period, today)
}

@Composable
fun PeriodStepper(view: PeriodView, onEarlier: () -> Unit, onLater: () -> Unit, onCustom: () -> Unit) {
    val range = view.range
    val text = if (range.kind == PeriodKind.DAY) dayName(range.shown.from, view.today).removePrefix("Today, ").removePrefix("Yesterday, ")
    else periodName(range.shown, view.today, withYear = range.kind != PeriodKind.WEEK)
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconAction(R.drawable.ic_previous, "Earlier", onEarlier)
        val middle = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }
        Words(text, Type.labelLarge, modifier = if (range.kind == PeriodKind.CUSTOM) middle.clickable(onClickLabel = "Change the dates", role = Role.Button, onClick = onCustom).padding(vertical = 12.dp) else middle, align = TextAlign.Center)
        IconAction(R.drawable.ic_next, "Later", onLater, enabled = range.full.to < view.today)
    }
}

/** A quiet note. It informs, and may offer one thing to do. */
@Composable
fun InfoNote(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().clip(Rounded).background(colours.selected).heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = if (action == null) 8.dp else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(R.drawable.ic_info, colours.textInk, 20.dp)
        Words(text, Type.bodySmall, modifier = Modifier.weight(1f))
        if (action != null) TextAction(action, onAction, edge = 4.dp)
    }
}

@Composable
fun UnreviewedNote(report: Report) {
    if (report.unreviewed == 0) return
    val go = LocalNavigator.current
    val what = if (report.unreviewed == 1) "1 unreviewed payment" else "${report.unreviewed} unreviewed payments"
    InfoNote("Includes $what, ${rupees(report.unreviewedSpent)}", Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp), "Review") { go.open(Screen.Review) }
}

/** Says what the totals leave out, so nobody has to guess why they differ from a bank statement. */
fun leftOut(report: Report): String = "Refunds are subtracted. " + when (report.moves) {
    0 -> "Moves between your own accounts are not counted."
    1 -> "1 move between your own accounts, ${rupees(report.moved)}, is not counted."
    else -> "${report.moves} moves between your own accounts, ${rupees(report.moved)}, are not counted."
}

@Composable
fun SmallPrint(text: String) = Words(text, Type.bodySmall, colours.textSecondary, Modifier.padding(horizontal = 16.dp, vertical = 12.dp))

/** To the nearest rupee, for amounts that only describe what is usual. */
fun about(paise: Long): String = "about " + rupees(Math.round(paise / 100.0) * 100)

fun usually(count: Int, usual: Long): String = payments(count) + if (count > 1) ", usually ${rupees(Math.round(usual / 100.0) * 100)}" else ""
