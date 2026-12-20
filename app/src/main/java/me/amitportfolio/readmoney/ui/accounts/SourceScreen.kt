package me.amitportfolio.readmoney.ui.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.Session
import me.amitportfolio.readmoney.core.Direction
import me.amitportfolio.readmoney.core.Report
import me.amitportfolio.readmoney.core.payments
import me.amitportfolio.readmoney.core.periodName
import me.amitportfolio.readmoney.core.report
import me.amitportfolio.readmoney.core.rupees
import me.amitportfolio.readmoney.core.signedRupees
import me.amitportfolio.readmoney.data.Account
import me.amitportfolio.readmoney.ui.LocalNavigator
import me.amitportfolio.readmoney.ui.Screen
import me.amitportfolio.readmoney.ui.components.AppButton
import me.amitportfolio.readmoney.ui.components.ButtonKind
import me.amitportfolio.readmoney.ui.components.DayChart
import me.amitportfolio.readmoney.ui.components.DrawOnce
import me.amitportfolio.readmoney.ui.components.EmptyState
import me.amitportfolio.readmoney.ui.components.Gap
import me.amitportfolio.readmoney.ui.components.InnerScreen
import me.amitportfolio.readmoney.ui.components.LoadingRows
import me.amitportfolio.readmoney.ui.components.Panel
import me.amitportfolio.readmoney.ui.components.Ruled
import me.amitportfolio.readmoney.ui.components.SectionHeader
import me.amitportfolio.readmoney.ui.components.SourceBadge
import me.amitportfolio.readmoney.ui.components.Words
import me.amitportfolio.readmoney.ui.reports.PeriodView
import me.amitportfolio.readmoney.ui.reports.about
import me.amitportfolio.readmoney.ui.reports.rangeFor
import me.amitportfolio.readmoney.ui.reports.wholeSlots
import me.amitportfolio.readmoney.ui.screenModel
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours

data class SourceState(
    val name: String, val view: PeriodView,
    /** Only this source's payments. */
    val own: Report,
    val share: Int,
    /** The other side: the apps used with a bank, or the banks used with an app. */
    val split: List<Source>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class SourceModel(session: Session, screen: Screen.Source) : ViewModel() {
    private val repository = session.repository

    val state = combine(repository.days(), session.settings.choices, ::Pair).flatMapLatest { (today, choices) ->
        val range = choices.calendar.rangeFor(screen.from, screen.to, today)
        combine(repository.linesBetween(range.compare.from, maxOf(range.shown.to, range.compare.to)), repository.accounts()) { lines, accounts ->
            val names: Map<String, Account> = accounts.associateBy { it.id }
            val all = report(lines, range)
            val own = report(lines.filter { if (screen.app != null) it.paidWith == screen.app else it.accountId == screen.account }, range)
            val group = if (screen.app != null) all.apps.find { it.app == screen.app } else all.accounts.find { it.id == screen.account }
            SourceState(
                screen.app?.label ?: names[screen.account]?.name ?: "Account not known", PeriodView(range, today, choices.calendar), own, group?.share ?: 0,
                (if (screen.app != null) own.accounts else own.apps).filter { it.payments > 0 || it.spent != 0L }.map { sourceOf(it, names) },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun SourceScreen(screen: Screen.Source) {
    val model = screenModel { SourceModel(it, screen) }
    val state by model.state.collectAsStateWithLifecycle()
    val go = LocalNavigator.current
    val now = state
    InnerScreen(now?.name ?: "", { go.back() }) {
        if (now == null) { LoadingRows(); return@InnerScreen }
        val range = now.view.range
        val own = now.own
        if (own.isEmpty) {
            EmptyState(R.drawable.ic_empty, "Nothing here", "No payments, ${periodName(range.shown, now.view.today)}.")
            return@InnerScreen
        }
        var chosen by rememberSaveable { mutableStateOf<String?>(null) }
        DrawOnce("source days") {
            Panel {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.semantics(mergeDescendants = true) {}) {
                        Words("Spent, " + periodName(range.shown, now.view.today), Type.bodySmall, colours.textSecondary)
                        Words(rupees(own.spent), Type.amountHero, colours.textInk)
                        Words(payments(own.payments) + if (now.share > 0) ", ${now.share}% of spending" else "", Type.bodySmall)
                    }
                    if (range.full.days > 1 && own.spent > 0) {
                        val highest = own.days.maxByOrNull { it.spent }?.date
                        DayChart(wholeSlots(own, now.view.today), now.view.today, chosen?.let(LocalDate::parse), { chosen = it?.toString() }, start = highest)
                    }
                }
            }
        }
        Gap(12.dp)
        Panel {
            val facts = listOfNotNull(
                Triple("Received", signedRupees(own.received), colours.textIn).takeIf { own.received > 0 },
                Triple("Refunded", "+" + rupees(own.accounts.sumOf { it.refunds }), colours.textIn).takeIf { own.accounts.sumOf { it.refunds } > 0 },
                Triple("Usual payment", about(median(own)), colours.text).takeIf { own.payments > 0 },
                Triple("Largest payment", rupees(own.largest.firstOrNull()?.amountMinor ?: 0), colours.text).takeIf { own.payments > 0 },
            )
            Ruled(facts, 16.dp) { (label, value, colour) -> Fact(label, value, colour) }
        }
        if (now.split.isNotEmpty()) {
            SectionHeader(if (screen.app != null) "Paid from" else "Paid with")
            Panel { Ruled(now.split, 60.dp) { SplitRow(it) } }
        }
        Column(Modifier.padding(16.dp)) {
            AppButton(
                "See ${payments(own.payments)}",
                { go.open(Screen.Payments(Direction.OUT, account = screen.account, app = screen.app, from = range.shown.from.toString(), to = range.shown.to.toString())) },
                Modifier.fillMaxWidth(), ButtonKind.SECONDARY,
            )
        }
    }
}

/** With one source in the report, its single group already holds the middle payment. */
private fun median(own: Report): Long = (own.accounts.singleOrNull() ?: own.apps.singleOrNull())?.usual ?: 0

@Composable
private fun Fact(label: String, value: String, colour: Color) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Words(label, Type.bodyLarge, modifier = Modifier.weight(1f))
        Words(value, Type.figuresRow, colour)
    }
}

@Composable
private fun SplitRow(source: Source) {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.heightIn(min = 68.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        SourceBadge(source.badge, source.colour, source.isApp)
        Column(Modifier.weight(1f)) {
            Words(source.name, Type.bodyStrong)
            Words(payments(source.group.payments), Type.bodySmall, colours.textSecondary)
        }
        Words(rupees(source.group.spent), Type.figuresRow)
    }
}
