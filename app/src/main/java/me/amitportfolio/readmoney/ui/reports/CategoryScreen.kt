package me.amitportfolio.readmoney.ui.reports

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
import me.amitportfolio.readmoney.core.PaymentLine
import me.amitportfolio.readmoney.core.PaymentType
import me.amitportfolio.readmoney.core.Report
import me.amitportfolio.readmoney.core.comparison
import me.amitportfolio.readmoney.core.median
import me.amitportfolio.readmoney.core.periodName
import me.amitportfolio.readmoney.core.report
import me.amitportfolio.readmoney.core.rupees
import me.amitportfolio.readmoney.core.shortPeriod
import me.amitportfolio.readmoney.core.spending
import me.amitportfolio.readmoney.data.Category
import me.amitportfolio.readmoney.ui.LocalNavigator
import me.amitportfolio.readmoney.ui.Screen
import me.amitportfolio.readmoney.ui.components.BarLine
import me.amitportfolio.readmoney.ui.components.DayChart
import me.amitportfolio.readmoney.ui.components.DrawOnce
import me.amitportfolio.readmoney.ui.components.EmptyState
import me.amitportfolio.readmoney.ui.components.IconAction
import me.amitportfolio.readmoney.ui.components.InnerScreen
import me.amitportfolio.readmoney.ui.components.LoadingRows
import me.amitportfolio.readmoney.ui.components.Panel
import me.amitportfolio.readmoney.ui.components.PaymentRow
import me.amitportfolio.readmoney.ui.components.Ruled
import me.amitportfolio.readmoney.ui.components.SectionHeader
import me.amitportfolio.readmoney.ui.components.Words
import me.amitportfolio.readmoney.ui.home.ComparisonLine
import me.amitportfolio.readmoney.ui.screenModel
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours

data class Shop(val id: String?, val name: String, val payments: Int, val usual: Long, val spent: Long)

data class CategoryState(val category: Category?, val view: PeriodView, val report: Report, val shops: List<Shop>, val payments: List<PaymentLine>)

@OptIn(ExperimentalCoroutinesApi::class)
class CategoryModel(session: Session, screen: Screen.Category) : ViewModel() {
    private val repository = session.repository

    val state = combine(repository.days(), session.settings.choices, ::Pair).flatMapLatest { (today, choices) ->
        val range = choices.calendar.rangeFor(screen.from, screen.to, today)
        combine(repository.linesBetween(range.compare.from, maxOf(range.shown.to, range.compare.to)), repository.categories()) { lines, categories ->
            val own = lines.filter { it.categoryId == screen.id }
            val now = own.filter { it.localDate in range.shown }
            CategoryState(categories.find { it.id == screen.id }, PeriodView(range, today, choices.calendar), report(own, range), shops(now), now)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/** Most money first. Payments without a shop name are kept together. */
fun shops(lines: List<PaymentLine>): List<Shop> = lines.filter { it.spending != 0L }.groupBy { it.merchantId }.map { (id, list) ->
    val expenses = list.filter { it.type == PaymentType.EXPENSE }
    Shop(id, list.first().merchantName ?: "No shop named", expenses.size, median(expenses.map { it.amountMinor }), list.sumOf { it.spending })
}.sortedByDescending { it.spent }

@Composable
fun CategoryScreen(screen: Screen.Category) {
    val model = screenModel { CategoryModel(it, screen) }
    val state by model.state.collectAsStateWithLifecycle()
    val go = LocalNavigator.current
    val now = state
    InnerScreen(now?.category?.name ?: "Category", { go.back() }, actions = {
        if (now?.category?.isSystem == false) IconAction(R.drawable.ic_edit, "Edit category", { go.open(Screen.CategoryForm(screen.id)) })
    }) {
        if (now == null) { LoadingRows(); return@InnerScreen }
        val (_, view, report, shops, list) = now
        val range = view.range
        val today = view.today
        if (list.isEmpty() && !report.hasPrevious) {
            EmptyState(R.drawable.ic_empty, "Nothing here yet", "No payments under this category, ${periodName(range.shown, today)}.")
            return@InnerScreen
        }
        var chosen by rememberSaveable { mutableStateOf<String?>(null) }
        DrawOnce("category days") {
            Panel {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.semantics(mergeDescendants = true) {}) {
                        Words("Spent, " + periodName(range.shown, today), Type.bodySmall, colours.textSecondary)
                        Words(rupees(report.spent), Type.amountHero, colours.textInk)
                        ComparisonLine(comparison(report.spent, report.previousSpent, report.hasPrevious, range, today))
                    }
                    if (range.full.days > 1 && list.isNotEmpty()) {
                        // With nothing spent today, the highest day says more than an empty one.
                        val start = report.days.filter { it.spent > 0 }.maxByOrNull { it.spent }?.date.takeIf { report.days.lastOrNull()?.spent == 0L }
                        DayChart(wholeSlots(report, today), today, chosen?.let(LocalDate::parse), { chosen = it?.toString() }, start = start)
                    }
                    if (report.hasPrevious) {
                        val most = maxOf(report.spent, report.previousSpent)
                        BarLine(shortPeriod(range.shown, today), report.spent, most, rupees(report.spent), labelWidth = 72.dp, valueWidth = 72.dp)
                        BarLine(shortPeriod(range.compare, today), report.previousSpent, most, rupees(report.previousSpent), colours.previous, labelWidth = 72.dp, valueWidth = 72.dp)
                    }
                }
            }
        }
        if (shops.isNotEmpty()) {
            SectionHeader("Shops")
            Panel { Ruled(shops.take(6), 16.dp) { ShopRow(it) } }
        }
        if (list.isNotEmpty()) {
            SectionHeader("Payments", if (list.size > 4) "See all" else null) {
                go.open(Screen.Payments(category = screen.id, from = range.shown.from.toString(), to = range.shown.to.toString()))
            }
            Panel { Ruled(list.take(4)) { line -> PaymentRow(line, today, { go.open(Screen.Payment(line.id)) }, withDay = true) } }
        }
    }
}

@Composable
private fun ShopRow(shop: Shop) {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.heightIn(min = 68.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Words(shop.name, Type.bodyStrong)
            Words(usually(shop.payments, shop.usual), Type.bodySmall, colours.textSecondary)
        }
        Words(rupees(shop.spent), Type.figuresRow)
    }
}
