package me.amitportfolio.readmoney.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import me.amitportfolio.readmoney.AlertAccess
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.ReadMoneyApp
import me.amitportfolio.readmoney.Session
import me.amitportfolio.readmoney.alerts.AlertListener
import me.amitportfolio.readmoney.core.Group
import me.amitportfolio.readmoney.core.PaymentLine
import me.amitportfolio.readmoney.core.PaymentStatus
import me.amitportfolio.readmoney.core.PeriodKind
import me.amitportfolio.readmoney.core.Report
import me.amitportfolio.readmoney.core.comparison
import me.amitportfolio.readmoney.core.payments
import me.amitportfolio.readmoney.core.periodName
import me.amitportfolio.readmoney.core.rupees
import me.amitportfolio.readmoney.core.signedRupees
import me.amitportfolio.readmoney.core.weekdayName
import me.amitportfolio.readmoney.data.Account
import me.amitportfolio.readmoney.ui.LocalBottomSpace
import me.amitportfolio.readmoney.ui.LocalNavigator
import me.amitportfolio.readmoney.ui.LocalWindow
import me.amitportfolio.readmoney.ui.Screen
import me.amitportfolio.readmoney.ui.SideBySide
import me.amitportfolio.readmoney.ui.alerts.rememberSmsAccess
import me.amitportfolio.readmoney.ui.alerts.whenWas
import me.amitportfolio.readmoney.ui.components.AppButton
import me.amitportfolio.readmoney.ui.components.Banner
import me.amitportfolio.readmoney.ui.components.BarsSkeleton
import me.amitportfolio.readmoney.ui.components.ButtonKind
import me.amitportfolio.readmoney.ui.components.CategoryRow
import me.amitportfolio.readmoney.ui.components.DayChart
import me.amitportfolio.readmoney.ui.components.DrawOnce
import me.amitportfolio.readmoney.ui.components.EmptyState
import me.amitportfolio.readmoney.ui.components.FiguresSkeleton
import me.amitportfolio.readmoney.ui.components.Gap
import me.amitportfolio.readmoney.ui.components.Glyph
import me.amitportfolio.readmoney.ui.components.KeyShape
import me.amitportfolio.readmoney.ui.components.Legend
import me.amitportfolio.readmoney.ui.components.Loaded
import me.amitportfolio.readmoney.ui.components.MoneyFigure
import me.amitportfolio.readmoney.ui.components.Panel
import me.amitportfolio.readmoney.ui.components.PaymentRow
import me.amitportfolio.readmoney.ui.components.PullToCheck
import me.amitportfolio.readmoney.ui.components.RecentSkeleton
import me.amitportfolio.readmoney.ui.components.Rule
import me.amitportfolio.readmoney.ui.components.Ruled
import me.amitportfolio.readmoney.ui.components.SectionHeader
import me.amitportfolio.readmoney.ui.components.Slot
import me.amitportfolio.readmoney.ui.components.SourceBadge
import me.amitportfolio.readmoney.ui.components.TabTopBar
import me.amitportfolio.readmoney.ui.components.TodayAndWeekSkeleton
import me.amitportfolio.readmoney.ui.components.Words
import me.amitportfolio.readmoney.ui.readable
import me.amitportfolio.readmoney.ui.reports.InfoNote
import me.amitportfolio.readmoney.ui.reports.wholeSlots
import me.amitportfolio.readmoney.ui.screenModel
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours

data class HomeState(
    val today: LocalDate, val month: Report, val week: Report, val recent: List<PaymentLine>, val accounts: Map<String, Account>,
    /** Days since the last backup, when it is time for another. */
    val backupDue: BackupDue?,
    val alerts: Alerts = Alerts(),
)

/** Whether payments record themselves, and how many wait for you. */
data class Alerts(val access: AlertAccess? = null, val stoppedAt: Instant? = null, val toReview: Int = 0, val checkTexts: Boolean = false)

sealed interface BackupDue {
    data object Never : BackupDue
    data class Days(val count: Long) : BackupDue
}

class HomeModel(session: Session) : ViewModel() {
    private val repository = session.repository

    @OptIn(ExperimentalCoroutinesApi::class)
    val state = combine(repository.days(), session.settings.choices, ::Pair).flatMapLatest { (today, choices) ->
        val month = choices.calendar.range(PeriodKind.MONTH, today, today)
        val week = choices.calendar.range(PeriodKind.WEEK, today, today)
        combine(repository.report(month), repository.report(week), repository.recent(12), repository.accounts(), repository.paymentCount()) { monthReport, weekReport, recent, accounts, count ->
            val due = when {
                choices.remindEvery == 0 || count < 10 -> null
                choices.lastBackup == null -> BackupDue.Never
                else -> ChronoUnit.DAYS.between(choices.lastBackup.atZone(repository.clock.zone).toLocalDate(), today).takeIf { it >= choices.remindEvery }?.let(BackupDue::Days)
            }
            HomeState(today, monthReport, weekReport, recent.filter { it.status != PaymentStatus.HELD }.take(4), accounts.associateBy { it.id }, due, Alerts(stoppedAt = choices.alertsStoppedAt, checkTexts = choices.checkTexts))
        }
    }.combine(combine(session.alertAccess, repository.capture.reviewCount(), ::Pair)) { state, (access, count) ->
        state.copy(alerts = state.alerts.copy(access = access, toReview = count))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun HomeScreen() {
    val model = screenModel { HomeModel(it) }
    val state by model.state.collectAsStateWithLifecycle()
    val go = LocalNavigator.current
    val app = LocalContext.current.applicationContext as ReadMoneyApp
    // Also when you come back to this tab from another.
    LaunchedEffect(Unit) { app.checkSoon() }
    Box(Modifier.fillMaxSize().background(colours.page)) {
        Column(Modifier.statusBarsPadding()) {
            TabTopBar("Read Money", { go.open(Screen.Search) }, { go.open(Screen.Settings) })
            PullToCheck { Loaded(state, { Loading() }) { Content(it) } }
        }
    }
}

@Composable
private fun Content(state: HomeState) {
    val go = LocalNavigator.current
    val month = state.month
    var chosen by rememberSaveable(state.today.toString()) { mutableStateOf<String?>(null) }
    val day = chosen?.let(LocalDate::parse)
    val window = LocalWindow.current
    val width = if (window.hasTwoPanes) Modifier.padding(horizontal = window.outside) else Modifier.readable(window.outside)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).then(width).padding(bottom = LocalBottomSpace.current)) {
        val place = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp)
        val alerts = state.alerts
        val context = LocalContext.current
        when (alerts.access) {
            AlertAccess.OFF -> Banner("Payments are not being recorded. Read Money can’t see your payment alerts.", "Turn on", { go.open(Screen.Setup) }, place)
            AlertAccess.STOPPED -> {
                val since = alerts.stoppedAt?.let { whenWas(it, LocalDate.now()) }
                val text = if (since == null) "Payment alerts have stopped. New payments may be missing."
                else "Payment alerts stopped ${if (since.startsWith("today")) since else "on $since"}. Payments since then may be missing."
                Banner(text, "Fix this", { AlertListener.reconnect(context); go.open(Screen.Sources) }, place)
            }
            else -> {}
        }
        // Android stops asking after two refusals, so a refusal leads to the page that explains what to do.
        val sms = rememberSmsAccess { go.open(Screen.Sources) }
        if (alerts.checkTexts && !sms.isAllowed && (alerts.access == AlertAccess.ON || alerts.access == AlertAccess.STOPPED)) {
            InfoNote("Bank texts can catch payments whose alert was missed", place, "Allow", sms.ask)
        }
        if (alerts.toReview > 0) {
            InfoNote(if (alerts.toReview == 1) "1 payment to review" else "${alerts.toReview} payments to review", place, "Review") { go.open(Screen.Review) }
        }
        val due = state.backupDue
        if (due != null) {
            val text = when (due) {
                BackupDue.Never -> "Your payments are only on this phone. Make a first backup."
                is BackupDue.Days -> "Your last backup was ${due.count} days ago"
            }
            Banner(text, "Back up", { go.open(Screen.Backup) }, place, R.drawable.ic_save)
        }
        val chart: @Composable ColumnScope.() -> Unit = {
            val slots = wholeSlots(month, state.today)
            DayChart(slots, state.today, day, { chosen = it?.toString() })
            DayLegend(slots, day, state.today)
            val listed = month.days.find { it.date == day }?.listed ?: 0
            if (day != null && listed > 0) {
                AppButton("See ${payments(listed)} on this day", { go.open(Screen.Payments(from = day.toString(), to = day.toString())) }, Modifier.fillMaxWidth(), ButtonKind.SECONDARY)
            }
        }
        val spent: @Composable () -> Unit = {
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Words("Spent, " + periodName(month.range.shown, state.today), Type.bodySmall, colours.textSecondary)
                Words(rupees(month.spent), Type.amountHero, colours.textInk)
                if (!month.isEmpty || month.hasPrevious) ComparisonLine(comparison(month.spent, month.previousSpent, month.hasPrevious, month.range, state.today))
            }
        }
        val todayAndWeek: @Composable RowScope.() -> Unit = {
            val today = month.days.lastOrNull()
            Figure("Today", rupees(today?.spent ?: 0), payments(today?.payments ?: 0), Modifier.weight(1f))
            Figure("This week", rupees(state.week.spent), payments(state.week.payments) + " since " + weekdayName(state.week.range.full.from), Modifier.weight(1f))
        }
        // From 600 wide, all four figures fit on one line, unless the text is large.
        val fourInRow = window.width >= 600.dp && LocalDensity.current.fontScale <= 1.3f && state.recent.isNotEmpty()
        val figures: @Composable () -> Unit = {
            DrawOnce("home month") {
                Panel {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (window.isLow && !month.isEmpty) {
                            // A low window has no room for the figures above the chart.
                            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                                Box(Modifier.weight(0.35f)) { spent() }
                                Column(Modifier.weight(0.65f), verticalArrangement = Arrangement.spacedBy(12.dp), content = chart)
                            }
                        } else {
                            spent()
                            if (!month.isEmpty) chart()
                        }
                        if (!month.isEmpty) Rule()
                        Row {
                            MoneyFigure("Received", signedRupees(month.received), colours.textIn, Modifier.weight(1f))
                            MoneyFigure("Net", signedRupees(month.net), modifier = Modifier.weight(1f))
                            if (fourInRow) todayAndWeek()
                        }
                    }
                }
            }
        }
        if (state.recent.isEmpty()) {
            figures()
            if (alerts.access == AlertAccess.OFF) {
                EmptyState(R.drawable.ic_empty, "No spending yet", "New payments won’t appear by themselves until you turn on payment alerts. You can also add them by hand.", "Set up payment alerts") { go.open(Screen.Setup) }
            } else {
                EmptyState(R.drawable.ic_empty, "No spending yet", "Add a payment, or wait for your next payment alert. Earlier payments can be filled in from your bank’s texts.", "Find earlier payments") { go.open(Screen.PastPayments) }
            }
            return@Column
        }
        val others: @Composable () -> Unit = {
            Gap(12.dp)
            Panel { Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), content = todayAndWeek) }
        }
        if (window.hasTwoPanes) {
            SideBySide(share = 0.56f, left = { figures(); if (!fourInRow) others(); WhereItWent(month) }, right = { Recent(state); BanksAndApps(state) })
        } else {
            figures()
            if (!fourInRow) others()
            Recent(state)
            WhereItWent(month)
            BanksAndApps(state)
        }
    }
}

@Composable
private fun Recent(state: HomeState) {
    val go = LocalNavigator.current
    SectionHeader("Recent payments", "See all") { go.select(1) }
    Panel { Ruled(state.recent) { line -> PaymentRow(line, state.today, { go.open(Screen.Payment(line.id)) }, withDay = line.localDate != state.today) } }
}

@Composable
private fun WhereItWent(month: Report) {
    val go = LocalNavigator.current
    val top = month.categories.filter { it.spent > 0 }.take(3)
    if (top.isEmpty()) return
    DrawOnce("home categories") {
        SectionHeader("Where it went", "See report") { go.select(2) }
        Panel {
            Ruled(top) { group ->
                CategoryRow(group, top.first().spent, { go.open(Screen.Category(group.id!!, month.range.full.from.toString(), month.range.full.to.toString())) })
            }
        }
    }
}

@Composable
private fun BanksAndApps(state: HomeState) {
    val go = LocalNavigator.current
    val known = state.month.accounts.filter { it.id != null && it.payments > 0 }
    if (known.isEmpty()) return
    SectionHeader("Banks and apps", "Compare") { go.select(3) }
    Panel {
        SourceLine("Used most", known.maxBy { it.payments }, state) { payments(it.payments) }
        Rule(60.dp)
        SourceLine("Most money", known.maxBy { it.spent }, state) { rupees(it.spent) }
    }
}

@Composable
fun ComparisonLine(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Glyph(R.drawable.ic_sort, colours.textSecondary, 16.dp)
        Words(text, Type.bodySmall)
    }
}

@Composable
fun DayLegend(slots: List<Slot>, chosen: LocalDate?, today: LocalDate) {
    Legend(
        listOfNotNull(
            Triple(if (chosen != null) "Chosen day" else "Spending", colours.spend, KeyShape.FILLED),
            Triple("Today", colours.today, KeyShape.FILLED).takeIf { chosen == null && slots.any { it.date == today } },
            Triple("Day money came in", colours.moneyIn, KeyShape.FILLED).takeIf { slots.any { it.received > 0 } },
        ),
    )
}

@Composable
private fun Figure(label: String, amount: String, detail: String, modifier: Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Words(label, Type.bodySmall, colours.textSecondary)
        Words(amount, Type.titleScreen)
        Words(detail, Type.bodySmall, colours.textSecondary)
    }
}

@Composable
private fun SourceLine(label: String, group: Group, state: HomeState, value: (Group) -> String) {
    val go = LocalNavigator.current
    val account = state.accounts[group.id]
    Row(
        Modifier.fillMaxWidth().clickable { go.open(Screen.Source(account = group.id, from = state.month.range.full.from.toString(), to = state.month.range.full.to.toString())) }
            .heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        SourceBadge(account?.badge ?: "?", account?.colour ?: 5, isApp = false)
        Words("$label: ${account?.name ?: group.name}", Type.bodyStrong, modifier = Modifier.weight(1f))
        Words(value(group), Type.figuresSmall, colours.textSecondary)
    }
}

@Composable
private fun Loading() {
    val window = LocalWindow.current
    if (window.hasTwoPanes) SideBySide(Modifier.padding(horizontal = window.outside), 0.56f, { FiguresSkeleton(withPairs = true); BarsSkeleton(3, 1) }, { RecentSkeleton() })
    else Column(Modifier.readable(window.outside)) {
        FiguresSkeleton(withPairs = true)
        if (window.width < 600.dp) TodayAndWeekSkeleton()
        RecentSkeleton()
    }
}
