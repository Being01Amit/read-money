package me.amitportfolio.readmoney.ui.accounts

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.Session
import me.amitportfolio.readmoney.core.Direction
import me.amitportfolio.readmoney.core.Group
import me.amitportfolio.readmoney.core.PaidWith
import me.amitportfolio.readmoney.core.PeriodKind
import me.amitportfolio.readmoney.core.Report
import me.amitportfolio.readmoney.core.payments
import me.amitportfolio.readmoney.core.rupees
import me.amitportfolio.readmoney.core.signedRupees
import me.amitportfolio.readmoney.data.Account
import me.amitportfolio.readmoney.ui.LocalBottomSpace
import me.amitportfolio.readmoney.ui.LocalNavigator
import me.amitportfolio.readmoney.ui.LocalWindow
import me.amitportfolio.readmoney.ui.Screen
import me.amitportfolio.readmoney.ui.SideBySide
import me.amitportfolio.readmoney.ui.components.AccountsSkeleton
import me.amitportfolio.readmoney.ui.components.Banner
import me.amitportfolio.readmoney.ui.components.BarLine
import me.amitportfolio.readmoney.ui.components.DrawOnce
import me.amitportfolio.readmoney.ui.components.EmptyState
import me.amitportfolio.readmoney.ui.components.Gap
import me.amitportfolio.readmoney.ui.components.Glyph
import me.amitportfolio.readmoney.ui.components.Loaded
import me.amitportfolio.readmoney.ui.components.Panel
import me.amitportfolio.readmoney.ui.components.Rule
import me.amitportfolio.readmoney.ui.components.Ruled
import me.amitportfolio.readmoney.ui.components.SectionHeader
import me.amitportfolio.readmoney.ui.components.Segments
import me.amitportfolio.readmoney.ui.components.ShareStrip
import me.amitportfolio.readmoney.ui.components.SourceBadge
import me.amitportfolio.readmoney.ui.components.StepperSkeleton
import me.amitportfolio.readmoney.ui.components.TabTopBar
import me.amitportfolio.readmoney.ui.components.Turning
import me.amitportfolio.readmoney.ui.components.Words
import me.amitportfolio.readmoney.ui.components.chosen
import me.amitportfolio.readmoney.ui.components.colour
import me.amitportfolio.readmoney.ui.components.sourceColour
import me.amitportfolio.readmoney.ui.payments.DateRangeSheet
import me.amitportfolio.readmoney.ui.readable
import me.amitportfolio.readmoney.ui.reports.PeriodChooser
import me.amitportfolio.readmoney.ui.reports.PeriodStepper
import me.amitportfolio.readmoney.ui.reports.PeriodView
import me.amitportfolio.readmoney.ui.reports.SmallPrint
import me.amitportfolio.readmoney.ui.reports.UnreviewedNote
import me.amitportfolio.readmoney.ui.reports.about
import me.amitportfolio.readmoney.ui.reports.leftOut
import me.amitportfolio.readmoney.ui.screenModel
import me.amitportfolio.readmoney.ui.theme.Motion
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours

/** A bank, card, cash or payment app as the comparisons show it. */
data class Source(val group: Group, val name: String, val badge: String, val colour: Int, val isApp: Boolean)

fun sourceOf(group: Group, accounts: Map<String, Account>): Source {
    if (group.app != null) return Source(group, group.app.label, group.app.badge, group.app.colour, isApp = true)
    val account = accounts[group.id]
    return Source(group, account?.name ?: group.name, account?.badge ?: "?", account?.colour ?: 5, isApp = false)
}

data class AccountsState(val view: PeriodView, val report: Report, val accounts: Map<String, Account>)

class AccountsModel(session: Session) : ViewModel() {
    val period = PeriodChooser(session)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state = period.view.flatMapLatest { view ->
        combine(session.repository.report(view.range), session.repository.accounts()) { report, accounts -> AccountsState(view, report, accounts.associateBy { it.id }) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun AccountsScreen() {
    val model = screenModel { AccountsModel(it) }
    val state by model.state.collectAsStateWithLifecycle()
    var apps by rememberSaveable { mutableStateOf(false) }
    var choosingDates by rememberSaveable { mutableStateOf(false) }
    val go = LocalNavigator.current
    Column(Modifier.fillMaxSize().background(colours.page).statusBarsPadding()) {
        TabTopBar("Accounts", { go.open(Screen.Search) }, { go.open(Screen.Settings) })
        val window = LocalWindow.current
        Column(Modifier.readable().padding(horizontal = 16.dp).padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // One payment has both a bank and an app. Two separate views mean it is never counted twice.
            val place by animateFloatAsState(if (apps) 1f else 0f, Motion.move(), label = "source")
            if (!window.hasTwoPanes) Row(Modifier.selectableGroup().underline(colours.ink, colours.rule) { place }) {
                SourceTab("Banks and cards", !apps, Modifier.weight(1f)) { apps = false }
                SourceTab("Payment apps", apps, Modifier.weight(1f)) { apps = true }
            }
            Segments(PeriodKind.entries, state?.view?.range?.kind ?: PeriodKind.MONTH, { it.label }, { if (it == PeriodKind.CUSTOM) choosingDates = true else model.period.setKind(it) })
        }
        val width = if (window.hasTwoPanes) Modifier.padding(horizontal = window.outside) else Modifier.readable(window.outside)
        Loaded(state, { Column(width) { StepperSkeleton(); if (window.hasTwoPanes) SideBySide(left = { AccountsSkeleton() }, right = { AccountsSkeleton() }) else AccountsSkeleton() } }) { now ->
            // Another period starts at the top, where its totals are. Coming back keeps your place.
            val scroll = rememberSaveable(now.view.range.full.toString(), saver = ScrollState.Saver) { ScrollState(0) }
            Column(Modifier.fillMaxSize().verticalScroll(scroll).then(width).padding(bottom = LocalBottomSpace.current)) {
                PeriodStepper(now.view, { model.period.earlier(now.view) }, { model.period.later(now.view) }, { choosingDates = true })
                Content(now, apps)
            }
            if (choosingDates) DateRangeSheet(now.view.range.shown.takeIf { now.view.range.kind == PeriodKind.CUSTOM }, now.view.today, now.view.rules, null, { choosingDates = false }) { if (it != null) model.period.setCustom(it) }
        }
    }
}

@Composable
private fun SourceTab(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.selectable(selected, role = Role.Tab, onClick = onClick).heightIn(min = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.heightIn(min = 48.dp).padding(bottom = 3.dp), contentAlignment = Alignment.Center) { Words(text, Type.labelLarge, if (selected) colours.textInk else colours.textSecondary) }
    }
}

/** The line under the two tabs. Its dark half slides to the chosen one. */
private fun Modifier.underline(ink: Color, rule: Color, place: () -> Float): Modifier = drawBehind {
    val high = 3.dp.toPx()
    val top = size.height - high
    val at = if (layoutDirection == LayoutDirection.Rtl) 1 - place() else place()
    drawRect(rule, Offset(0f, top), Size(size.width, high))
    drawRoundRect(ink, Offset(size.width / 2 * at, top), Size(size.width / 2, high), CornerRadius(high))
}

@Composable
private fun Content(state: AccountsState, apps: Boolean) {
    val go = LocalNavigator.current
    if (state.used(apps).isEmpty()) {
        EmptyState(R.drawable.ic_bank, "Nothing to compare yet", "No payments in this period. Choose another one, or add a payment.", "Add payment") { go.open(Screen.PaymentForm()) }
        return
    }
    UnreviewedNote(state.report)
    if (LocalWindow.current.hasTwoPanes) {
        // Side by side, each still adds up to all spending.
        SideBySide(left = { SectionHeader("Banks and cards"); Side(state, apps = false) }, right = { SectionHeader("Payment apps"); Side(state, apps = true) })
        Gap(12.dp)
        Box(Modifier.readable()) { MoreDetail(state, state.used(apps = false) + state.used(apps = true)) }
    } else {
        Side(state, apps)
        Gap(12.dp)
        MoreDetail(state, state.used(apps))
    }
    SmallPrint(leftOut(state.report))
}

private fun AccountsState.sources(apps: Boolean) = (if (apps) report.apps else report.accounts).map { sourceOf(it, accounts) }
private fun AccountsState.used(apps: Boolean) = sources(apps).filter { it.group.payments > 0 || it.group.spent != 0L }

/** All spending, split by bank or by app. */
@Composable
private fun Side(state: AccountsState, apps: Boolean) {
    val go = LocalNavigator.current
    val report = state.report
    val range = state.view.range
    val sources = state.sources(apps)
    val used = state.used(apps)
    var picked by rememberSaveable(range.full.toString(), apps) { mutableStateOf<String?>(null) }
    val open = { s: Source ->
        go.open(Screen.Source(account = s.group.id.takeIf { !s.isApp }, app = s.group.app, from = range.full.from.toString(), to = range.full.to.toString()))
    }
    // "Without an app" and "App not known" are part of the whole, but neither is an app to name as the most used.
    val named = used.filter { it.group.app != PaidWith.NO_APP && it.group.app != PaidWith.UNKNOWN && (it.isApp || it.group.id != null) }.ifEmpty { used }
    val most = named.maxBy { it.group.payments }
    val richest = named.maxBy { it.group.spent }
    Panel {
        Headline("Used most", most, payments(most.group.payments)) { open(most) }
        Rule(60.dp)
        Headline("Most money", richest, rupees(richest.group.spent)) { open(richest) }
    }

    DrawOnce(if (apps) "shares by app" else "shares by bank") {
        SectionHeader("How ${rupees(report.spent)} was paid")
        Panel {
            Box(Modifier.padding(horizontal = 16.dp)) {
                ShareStrip(
                    used.map { it.group.spent to sourceColour(it.colour) }, "Shares of spending: " + used.joinToString { "${it.name} ${it.group.share}%" },
                    chosen = used.indexOfFirst { it.name == picked }.takeIf { it >= 0 },
                ) { i -> picked = i?.let { used[it].name } }
            }
            Rule()
            val mostPayments = used.maxOf { it.group.payments }.toLong()
            val mostSpent = used.maxOf { it.group.spent }
            Ruled(used, 60.dp) { s ->
                SourceRow(s, if (s.group.share > 0) "${s.group.share}% of spending" else "", { open(s) }, s.name == picked) {
                    // Two bars on purpose: often used and expensive are different things.
                    BarLine("Payments", s.group.payments.toLong(), mostPayments, s.group.payments.toString(), colours.previous, part = true)
                    BarLine("Money", s.group.spent, mostSpent, rupees(s.group.spent), part = true)
                }
            }
        }
    }
    val unknown = report.apps.find { it.app == PaidWith.UNKNOWN }?.payments ?: 0
    if (apps && unknown > 0) {
        Banner(
            if (unknown == 1) "1 payment doesn't say which app was used" else "$unknown payments don't say which app was used", "Add it",
            { go.open(Screen.Payments(Direction.OUT, app = PaidWith.UNKNOWN, from = range.shown.from.toString(), to = range.shown.to.toString())) },
            Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp), R.drawable.ic_info,
        )
    }

    DrawOnce(if (apps) "flows by app" else "flows by bank") {
        SectionHeader("Money out and in")
        Panel {
            val flows = sources.filter { it.group.spent != 0L || it.group.received > 0 }
            val top = flows.maxOf { maxOf(it.group.spent, it.group.received) }
            Ruled(flows, 60.dp) { s ->
                SourceRow(s, payments(s.group.payments), { open(s) }) {
                    BarLine("Out", s.group.spent, top, rupees(s.group.spent), labelWidth = 32.dp, valueWidth = 72.dp, part = true)
                    BarLine("In", s.group.received, top, signedRupees(s.group.received), colours.moneyIn, if (s.group.received > 0) colours.textIn else colours.text, 32.dp, 72.dp, part = true)
                }
            }
        }
    }
}

@Composable
private fun Headline(label: String, source: Source, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        SourceBadge(source.badge, source.colour, source.isApp)
        Words("$label: ${source.name}", Type.bodyStrong, modifier = Modifier.weight(1f))
        Words(value, Type.figuresSmall, colours.textSecondary)
    }
}

@Composable
private fun SourceRow(source: Source, detail: String, onClick: () -> Unit, picked: Boolean = false, bars: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().chosen(picked).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SourceBadge(source.badge, source.colour, source.isApp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Words(source.name, Type.bodyStrong, modifier = Modifier.weight(1f))
                Words(detail, Type.bodySmall, colours.textSecondary)
                Glyph(R.drawable.ic_next, colours.textSecondary, 20.dp)
            }
            bars()
        }
    }
}

@Composable
private fun MoreDetail(state: AccountsState, used: List<Source>) {
    var open by rememberSaveable { mutableStateOf(false) }
    Panel {
        Row(
            Modifier.fillMaxWidth().clickable { open = !open }.semantics { stateDescription = if (open) "Open" else "Closed" }.padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Words("More detail", Type.bodyStrong)
                Words("Usual payment size, and which app uses which bank", Type.bodySmall, colours.textSecondary)
            }
            Turning(open)
        }
        AnimatedVisibility(open, enter = expandVertically(Motion.move()) + fadeIn(Motion.move()), exit = shrinkVertically(Motion.move()) + fadeOut(Motion.move())) {
            Column {
                Rule()
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Words("Usual payment", Type.labelMedium, colours.textSecondary)
                    for (s in used.filter { it.group.payments > 0 }) {
                        Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            SourceBadge(s.badge, s.colour, s.isApp)
                            Words(s.name, Type.bodyLarge, modifier = Modifier.weight(1f))
                            Words(about(s.group.usual), Type.figuresSmall)
                        }
                    }
                    Words("The middle payment when sorted by size, so one large payment does not distort it.", Type.bodySmall, colours.textSecondary)
                }
                Rule()
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Words("Payments by app and bank", Type.labelMedium, colours.textSecondary)
                    AppGrid(state)
                }
            }
        }
    }
}

/** How often each app is used with each bank. Every square prints its number, so the shade is only a help. */
@Composable
private fun AppGrid(state: AccountsState) {
    val report = state.report
    val banks = report.accounts.filter { it.payments > 0 }.map { sourceOf(it, state.accounts) }
    val apps = report.apps.filter { it.payments > 0 }.map { sourceOf(it, state.accounts) }
    val most = report.appUse.values.maxOrNull() ?: 1
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(2f))
            for (b in banks) Box(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = b.name }, contentAlignment = Alignment.Center) { SourceBadge(b.badge, b.colour, isApp = false) }
        }
        for (a in apps) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Words(a.name, Type.labelMedium, modifier = Modifier.weight(2f))
                for (b in banks) {
                    val count = report.appUse[a.group.app!! to b.group.id] ?: 0
                    val shade = if (count == 0) Color.Transparent else colours.previous.copy(alpha = 0.15f + 0.5f * count / most)
                    Box(
                        Modifier.weight(1f).padding(horizontal = 2.dp).heightIn(min = 40.dp).clip(RoundedCornerShape(4.dp)).background(shade).semantics(mergeDescendants = true) { contentDescription = "${a.name} with ${b.name}: $count" },
                        contentAlignment = Alignment.Center,
                    ) { Words(count.toString(), Type.figuresSmall, if (count == 0) colours.textSecondary else colours.text) }
                }
            }
        }
    }
}
