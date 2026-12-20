package me.amitportfolio.readmoney.ui.reports

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.verticalScroll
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
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.Session
import me.amitportfolio.readmoney.core.DayFigure
import me.amitportfolio.readmoney.core.Group
import me.amitportfolio.readmoney.core.PaymentLine
import me.amitportfolio.readmoney.core.PaymentStatus
import me.amitportfolio.readmoney.core.Period
import me.amitportfolio.readmoney.core.PeriodKind
import me.amitportfolio.readmoney.core.Report
import me.amitportfolio.readmoney.core.ReportRange
import me.amitportfolio.readmoney.core.RunningTotal
import me.amitportfolio.readmoney.core.comparison
import me.amitportfolio.readmoney.core.dayFigures
import me.amitportfolio.readmoney.core.payments
import me.amitportfolio.readmoney.core.report
import me.amitportfolio.readmoney.core.runningTotal
import me.amitportfolio.readmoney.core.rupees
import me.amitportfolio.readmoney.core.shortDay
import me.amitportfolio.readmoney.core.shortPeriod
import me.amitportfolio.readmoney.core.signedRupees
import me.amitportfolio.readmoney.data.LastTime
import me.amitportfolio.readmoney.ui.LocalBottomSpace
import me.amitportfolio.readmoney.ui.LocalNavigator
import me.amitportfolio.readmoney.ui.LocalWindow
import me.amitportfolio.readmoney.ui.Screen
import me.amitportfolio.readmoney.ui.SideBySide
import me.amitportfolio.readmoney.ui.components.AppButton
import me.amitportfolio.readmoney.ui.components.Bar
import me.amitportfolio.readmoney.ui.components.BarLine
import me.amitportfolio.readmoney.ui.components.BarsSkeleton
import me.amitportfolio.readmoney.ui.components.ButtonKind
import me.amitportfolio.readmoney.ui.components.CategoryIcon
import me.amitportfolio.readmoney.ui.components.CategoryRow
import me.amitportfolio.readmoney.ui.components.DayChart
import me.amitportfolio.readmoney.ui.components.DrawOnce
import me.amitportfolio.readmoney.ui.components.EmptyState
import me.amitportfolio.readmoney.ui.components.FiguresSkeleton
import me.amitportfolio.readmoney.ui.components.KeyShape
import me.amitportfolio.readmoney.ui.components.Legend
import me.amitportfolio.readmoney.ui.components.Loaded
import me.amitportfolio.readmoney.ui.components.Panel
import me.amitportfolio.readmoney.ui.components.PaymentRow
import me.amitportfolio.readmoney.ui.components.Rule
import me.amitportfolio.readmoney.ui.components.Ruled
import me.amitportfolio.readmoney.ui.components.RunningChart
import me.amitportfolio.readmoney.ui.components.SectionHeader
import me.amitportfolio.readmoney.ui.components.Segments
import me.amitportfolio.readmoney.ui.components.Slot
import me.amitportfolio.readmoney.ui.components.StepperSkeleton
import me.amitportfolio.readmoney.ui.components.TabTopBar
import me.amitportfolio.readmoney.ui.components.Words
import me.amitportfolio.readmoney.ui.components.categoryIcon
import me.amitportfolio.readmoney.ui.home.ComparisonLine
import me.amitportfolio.readmoney.ui.home.DayLegend
import me.amitportfolio.readmoney.ui.payments.DateRangeSheet
import me.amitportfolio.readmoney.ui.readable
import me.amitportfolio.readmoney.ui.screenModel
import me.amitportfolio.readmoney.ui.theme.Motion
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours

data class ReportState(
    val view: PeriodView, val report: Report,
    /** A day is shown within its last seven days, and a week beside the whole week before. */
    val slots: List<Slot>,
    val listedOn: Map<LocalDate, Int>,
    val dayPayments: List<PaymentLine>,
    val lastTimes: Map<String, LastTime?>,
    /** Only for a month with one before it. */
    val running: RunningTotal?,
)

class ReportsModel(session: Session) : ViewModel() {
    val period = PeriodChooser(session)
    private val repository = session.repository

    @OptIn(ExperimentalCoroutinesApi::class)
    val state = period.view.flatMapLatest { view ->
        val range = view.range
        val chart = chartPeriod(view)
        val weekBefore = Period(range.full.from.minusDays(7), range.full.from.minusDays(1)).takeIf { range.kind == PeriodKind.WEEK }
        val from = listOfNotNull(range.compare.from, chart.from, weekBefore?.from).min()
        repository.linesBetween(from, maxOf(range.shown.to, range.compare.to)).map { lines ->
            val report = report(lines, range)
            val figures = dayFigures(lines, chart)
            ReportState(
                view, report, slots(range, view.today, figures, weekBefore?.let { dayFigures(lines, it) }), figures.associate { it.date to it.listed },
                if (range.kind == PeriodKind.DAY) lines.filter { it.localDate == range.shown.from && it.status != PaymentStatus.HELD } else emptyList(),
                report.largest.associate { it.id to repository.lastTime(it) }, runningTotal(lines, range),
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

private fun chartPeriod(view: PeriodView): Period = view.range.full.let { if (view.range.kind == PeriodKind.DAY) Period(it.from.minusDays(6), it.from) else it }

/** The chart's days, with labels far enough apart to read. */
fun slots(range: ReportRange, today: LocalDate, figures: List<DayFigure>, before: List<DayFigure>? = null): List<Slot> {
    val step = if (figures.size <= 10) 1 else if (figures.size <= 31) 7 else (figures.size + 3) / 4
    return figures.mapIndexed { i, day ->
        val come = day.date <= today
        val label = when {
            range.kind == PeriodKind.WEEK -> day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
            i % step != 0 -> null
            figures.size > 31 -> shortDay(day.date, today)
            else -> day.date.dayOfMonth.toString()
        }
        Slot(day.date, day.spent.coerceAtLeast(0).takeIf { come }, day.received, label, before?.getOrNull(i)?.spent?.coerceAtLeast(0))
    }
}

/** The report's days, with the days to come kept as empty places. */
fun wholeSlots(report: Report, today: LocalDate): List<Slot> =
    slots(report.range, today, report.days + report.range.full.dates().drop(report.days.size).map { DayFigure(it, 0, 0) })

@Composable
fun ReportsScreen() {
    val model = screenModel { ReportsModel(it) }
    val state by model.state.collectAsStateWithLifecycle()
    var choosingDates by rememberSaveable { mutableStateOf(false) }
    val go = LocalNavigator.current
    Column(Modifier.fillMaxSize().background(colours.page).statusBarsPadding()) {
        TabTopBar("Reports", { go.open(Screen.Search) }, { go.open(Screen.Settings) })
        val now = state
        Segments(PeriodKind.entries, now?.view?.range?.kind ?: PeriodKind.MONTH, { it.label }, { if (it == PeriodKind.CUSTOM) choosingDates = true else model.period.setKind(it) }, Modifier.readable().padding(horizontal = 16.dp).padding(bottom = 8.dp))
        val window = LocalWindow.current
        val width = if (window.hasTwoPanes) Modifier.padding(horizontal = window.outside) else Modifier.readable(window.outside)
        Loaded(state, { Column(width) { StepperSkeleton(); Loading() } }) { now ->
            // Another period starts at the top, where its totals are. Coming back keeps your place.
            val scroll = rememberSaveable(now.view.range.full.toString(), saver = ScrollState.Saver) { ScrollState(0) }
            Column(Modifier.fillMaxSize().verticalScroll(scroll).then(width).padding(bottom = LocalBottomSpace.current)) {
                PeriodStepper(now.view, { model.period.earlier(now.view) }, { model.period.later(now.view) }, { choosingDates = true })
                Content(now) { model.period.showDay(it) }
            }
            if (choosingDates) DateRangeSheet(now.view.range.shown.takeIf { now.view.range.kind == PeriodKind.CUSTOM }, now.view.today, now.view.rules, null, { choosingDates = false }) { if (it != null) model.period.setCustom(it) }
        }
    }
}

@Composable
private fun Loading() {
    if (LocalWindow.current.hasTwoPanes) SideBySide(left = { FiguresSkeleton(withPairs = false); BarsSkeleton(2, 1) }, right = { BarsSkeleton(5, 1) })
    else { FiguresSkeleton(withPairs = false); BarsSkeleton(2, 2) }
}

@Composable
private fun Content(state: ReportState, onShowDay: (LocalDate) -> Unit) {
    val (view, report) = state
    val range = view.range
    val today = view.today
    val go = LocalNavigator.current
    if (report.isEmpty) {
        val what = when (range.kind) {
            PeriodKind.DAY -> "on this day"
            PeriodKind.WEEK -> if (today in range.full) "this week" else "in this week"
            PeriodKind.MONTH -> if (today in range.full) "this month" else "in this month"
            PeriodKind.CUSTOM -> "on these dates"
        }
        EmptyState(R.drawable.ic_chart, "No spending $what", "Choose another period, or add a payment.", "Add payment") { go.open(Screen.PaymentForm()) }
        return
    }
    var chosen by rememberSaveable(range.full.toString()) { mutableStateOf<String?>(null) }
    val day = if (range.kind == PeriodKind.DAY) range.shown.from.takeIf { it != today } else chosen?.let(LocalDate::parse)
    UnreviewedNote(report)
    val window = LocalWindow.current
    val running: @Composable () -> Unit = { if (state.running != null) RunningTotals(state, state.running) }
    if (window.hasTwoPanes) {
        // Only a month has a second chart. Other periods start with their categories.
        SideBySide(left = { Days(state, day, { chosen = it }, onShowDay); InAndOut(state); Changes(state) }, right = { running(); Categories(state); ListedPayments(state) })
    } else {
        Days(state, day, { chosen = it }, onShowDay)
        if (window.width >= 600.dp && state.running != null) SideBySide(left = { InAndOut(state) }, right = { running() }) else { InAndOut(state); running() }
        Categories(state)
        Changes(state)
        ListedPayments(state)
    }
    SmallPrint(leftOut(report))
}

@Composable
private fun Days(state: ReportState, day: LocalDate?, onChoose: (String?) -> Unit, onShowDay: (LocalDate) -> Unit) {
    val go = LocalNavigator.current
    val report = state.report
    val range = state.view.range
    val today = state.view.today
    DrawOnce("report days") {
        Panel {
            val total: @Composable () -> Unit = {
                Column(Modifier.semantics(mergeDescendants = true) {}) {
                    Words("Spent", Type.bodySmall, colours.textSecondary)
                    Words(rupees(report.spent), Type.amountHero, colours.textInk)
                    ComparisonLine(comparison(report.spent, report.previousSpent, report.hasPrevious, range, today))
                }
            }
            val chart: @Composable ColumnScope.() -> Unit = {
                DayChart(state.slots, today, day, { if (range.kind == PeriodKind.DAY) it?.let(onShowDay) else onChoose(it?.toString()) })
                if (range.kind == PeriodKind.WEEK) WeekLegend(today in range.full, day != null) else DayLegend(state.slots, day, today)
                val listed = state.listedOn[day] ?: 0
                if (day != null && range.kind != PeriodKind.DAY && listed > 0) {
                    AppButton("See ${payments(listed)} on this day", { go.open(Screen.Payments(from = day.toString(), to = day.toString())) }, Modifier.fillMaxWidth(), ButtonKind.SECONDARY)
                }
            }
            if (LocalWindow.current.isLow) {
                // A low window has no room for the total above the chart.
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Box(Modifier.weight(0.35f)) { total() }
                    Column(Modifier.weight(0.65f), verticalArrangement = Arrangement.spacedBy(12.dp), content = chart)
                }
            } else {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { total(); chart() }
            }
        }
    }
}

/** How this month adds up beside the one before it. */
@Composable
private fun RunningTotals(state: ReportState, total: RunningTotal) {
    val (range, today) = state.view
    var reading by rememberSaveable(range.full.toString()) { mutableStateOf<String?>(null) }
    DrawOnce("report running total") {
        SectionHeader("Adding up over the month")
        Panel { Box(Modifier.padding(16.dp)) { RunningChart(total, today in range.full, today, reading?.let(LocalDate::parse)) { reading = it?.toString() } } }
    }
}

@Composable
private fun InAndOut(state: ReportState) {
    val report = state.report
    val range = state.view.range
    val today = state.view.today
    DrawOnce("report in and out") {
        SectionHeader("Money in and out")
        Panel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val most = maxOf(report.spent, report.received)
                BarLine("Spent", report.spent, most, rupees(report.spent), labelWidth = 72.dp, valueWidth = 72.dp)
                BarLine("Received", report.received, most, signedRupees(report.received), colours.moneyIn, if (report.received > 0) colours.textIn else colours.text, 72.dp, 72.dp)
                Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                    Words("Net", Type.bodyStrong, modifier = Modifier.weight(1f))
                    Words(signedRupees(report.net), Type.figuresRow)
                }
                if (report.hasPrevious) {
                    Rule()
                    Words(if (range.unfinished || range.kind == PeriodKind.DAY) "Spending on the same days" else "Spending compared", Type.labelMedium, colours.textSecondary)
                    val both = maxOf(report.spent, report.previousSpent)
                    BarLine(if (range.kind == PeriodKind.DAY && range.shown.from == today) "Today" else shortPeriod(range.shown, today), report.spent, both, rupees(report.spent), labelWidth = 72.dp, valueWidth = 72.dp)
                    BarLine(if (range.kind == PeriodKind.DAY && range.shown.from == today) "Yesterday" else shortPeriod(range.compare, today), report.previousSpent, both, rupees(report.previousSpent), colours.previous, labelWidth = 72.dp, valueWidth = 72.dp)
                }
            }
        }
    }
}

@Composable
private fun Categories(state: ReportState) {
    val go = LocalNavigator.current
    val report = state.report
    val categories = report.categories.filter { it.payments > 0 || it.spent != 0L }
    if (categories.isNotEmpty()) DrawOnce("report categories") {
        SectionHeader("Categories", "Manage") { go.open(Screen.Categories) }
        Panel { Ruled(categories) { ExpandingCategory(it, categories.first().spent, state) } }
    }
}

@Composable
private fun Changes(state: ReportState) {
    val report = state.report
    val range = state.view.range
    if (range.kind == PeriodKind.MONTH && report.hasPrevious) {
        val changes = report.categories.filter { it.spent != it.previous }.sortedByDescending { Math.abs(it.spent - it.previous) }.take(3)
        if (changes.isNotEmpty()) {
            SectionHeader("What changed most")
            Panel { Ruled(changes) { ChangeRow(it) } }
        }
    }
}

@Composable
private fun ListedPayments(state: ReportState) {
    val go = LocalNavigator.current
    val report = state.report
    val range = state.view.range
    val today = state.view.today
    if (range.kind == PeriodKind.DAY) {
        SectionHeader("Payments", "See all") { range.shown.from.toString().let { go.open(Screen.Payments(from = it, to = it)) } }
        Panel { Ruled(state.dayPayments) { line -> PaymentRow(line, today, { go.open(Screen.Payment(line.id)) }) } }
    } else if (report.largest.isNotEmpty()) {
        SectionHeader("Largest payments")
        Panel {
            Ruled(report.largest) { line ->
                val last = state.lastTimes[line.id]
                val then = when {
                    line.merchantId == null -> ""
                    last == null -> ". First payment here"
                    last.amountMinor == line.amountMinor -> ". Same as last time"
                    else -> ". Last time ${rupees(last.amountMinor)}"
                }
                PaymentRow(line, today, { go.open(Screen.Payment(line.id)) }, detail = shortDay(line.localDate, today) + then)
            }
        }
    }
}

@Composable
private fun WeekLegend(current: Boolean, dayChosen: Boolean) {
    Legend(
        listOfNotNull(
            Triple(if (dayChosen) "Chosen day" else if (current) "This week" else "That week", colours.spend, KeyShape.FILLED),
            Triple("Today", colours.today, KeyShape.FILLED).takeIf { current && !dayChosen },
            Triple(if (current) "Last week" else "Week before", colours.previous, KeyShape.OUTLINED),
        ),
    )
}

@Composable
private fun ExpandingCategory(group: Group, most: Long, state: ReportState) {
    var open by rememberSaveable(group.id, state.view.range.full.toString()) { mutableStateOf(false) }
    val go = LocalNavigator.current
    val range = state.view.range
    CategoryRow(group, most, { open = !open }, expanded = open) {
        AnimatedVisibility(open, enter = expandVertically(Motion.move()) + fadeIn(Motion.move()), exit = shrinkVertically(Motion.move()) + fadeOut(Motion.move())) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (state.report.hasPrevious) {
                    Bar(group.previous, most, colours.previous)
                    Words("${shortPeriod(range.compare, state.view.today)}: ${rupees(group.previous)}. " + comparison(group.spent, group.previous, true, range, state.view.today), Type.bodySmall, colours.textSecondary)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (group.id != null) {
                        AppButton("See more", { go.open(Screen.Category(group.id, range.full.from.toString(), range.full.to.toString())) }, kind = ButtonKind.SECONDARY)
                        AppButton(payments(group.payments), { go.open(Screen.Payments(category = group.id, from = range.shown.from.toString(), to = range.shown.to.toString())) }, kind = ButtonKind.TEXT)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChangeRow(group: Group) {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryIcon(categoryIcon(group.icon))
        Column(Modifier.weight(1f)) {
            Words(group.name, Type.bodyStrong)
            Words("${rupees(group.previous)} before, ${rupees(group.spent)} now", Type.bodySmall, colours.textSecondary)
        }
        val change = group.spent - group.previous
        Words(rupees(Math.abs(change)) + if (change > 0) " more" else " less", Type.labelMedium)
    }
}
