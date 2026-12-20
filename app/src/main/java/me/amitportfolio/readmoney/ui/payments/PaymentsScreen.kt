package me.amitportfolio.readmoney.ui.payments

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import androidx.paging.insertSeparators
import androidx.paging.map
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.Session
import me.amitportfolio.readmoney.core.Direction
import me.amitportfolio.readmoney.core.Filter
import me.amitportfolio.readmoney.core.PaidWith
import me.amitportfolio.readmoney.core.PaymentLine
import me.amitportfolio.readmoney.core.dayName
import me.amitportfolio.readmoney.core.monthName
import me.amitportfolio.readmoney.core.payments
import me.amitportfolio.readmoney.core.periodName
import me.amitportfolio.readmoney.core.rupees
import me.amitportfolio.readmoney.core.signedRupees
import me.amitportfolio.readmoney.data.Account
import me.amitportfolio.readmoney.data.Bucket
import me.amitportfolio.readmoney.data.Category
import me.amitportfolio.readmoney.data.Choices
import me.amitportfolio.readmoney.data.Repository
import me.amitportfolio.readmoney.ui.LocalBottomSpace
import me.amitportfolio.readmoney.ui.LocalNavigator
import me.amitportfolio.readmoney.ui.LocalWindow
import me.amitportfolio.readmoney.ui.Screen
import me.amitportfolio.readmoney.ui.components.BottomButton
import me.amitportfolio.readmoney.ui.components.Chip
import me.amitportfolio.readmoney.ui.components.ChoiceRow
import me.amitportfolio.readmoney.ui.components.DayHeader
import me.amitportfolio.readmoney.ui.components.EmptyState
import me.amitportfolio.readmoney.ui.components.FiltersSkeleton
import me.amitportfolio.readmoney.ui.components.IconAction
import me.amitportfolio.readmoney.ui.components.ListItem
import me.amitportfolio.readmoney.ui.components.Loaded
import me.amitportfolio.readmoney.ui.components.LoadingRows
import me.amitportfolio.readmoney.ui.components.PaymentRow
import me.amitportfolio.readmoney.ui.components.PullToCheck
import me.amitportfolio.readmoney.ui.components.RowBlocks
import me.amitportfolio.readmoney.ui.components.Rule
import me.amitportfolio.readmoney.ui.components.SectionHeader
import me.amitportfolio.readmoney.ui.components.Segments
import me.amitportfolio.readmoney.ui.components.Sheet
import me.amitportfolio.readmoney.ui.components.TabTopBar
import me.amitportfolio.readmoney.ui.components.Words
import me.amitportfolio.readmoney.ui.readable
import me.amitportfolio.readmoney.ui.screenModel
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours

/** A payment, or the heading above a day or month of them. */
sealed interface ListRow {
    data class Heading(val bucket: String) : ListRow
    data class Line(val line: PaymentLine) : ListRow
}

/** Puts a heading before the first payment of each day, or each month. */
fun Flow<PagingData<PaymentLine>>.withHeadings(monthly: Boolean): Flow<PagingData<ListRow>> = map { page ->
    val bucket = { line: PaymentLine -> line.localDate.toString().let { if (monthly) it.take(7) else it } }
    page.map { ListRow.Line(it) }.insertSeparators { before, after ->
        after?.line?.let(bucket)?.takeIf { it != before?.line?.let(bucket) }?.let { ListRow.Heading(it) }
    }
}

data class PaymentsState(
    val today: LocalDate, val filter: Filter, val totals: Map<String, Bucket>, val categories: List<Category>, val accounts: List<Account>, val choices: Choices,
)

@OptIn(ExperimentalCoroutinesApi::class)
class PaymentsModel(session: Session, start: Filter) : ViewModel() {
    private val repository = session.repository
    private val filter = MutableStateFlow(start)

    val rows = filter.flatMapLatest { repository.matching(it) }.withHeadings(monthly = false).cachedIn(viewModelScope)
    val state = filter.flatMapLatest { f ->
        combine(repository.days(), repository.buckets(f), repository.categories(), repository.accounts(), session.settings.choices) { today, totals, categories, accounts, choices ->
            PaymentsState(today, f, totals, categories, accounts, choices)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun change(how: (Filter) -> Filter) = filter.update(how)

    /** Follows the current filters, so the numbers in a sheet are what you will get. */
    fun <T> live(how: (Repository, Filter) -> Flow<T>): Flow<T> = filter.flatMapLatest { how(repository, it) }
}

private enum class Open { CATEGORY, BANK, APP, DATES }

/** With [start], the list was opened from another screen and has a Back button. Without, it is the Transactions tab. */
@Composable
fun PaymentsScreen(start: Filter?) {
    val model = screenModel { PaymentsModel(it, start ?: Filter()) }
    val state by model.state.collectAsStateWithLifecycle()
    val rows = model.rows.collectAsLazyPagingItems()
    var open by rememberSaveable { mutableStateOf<Open?>(null) }
    val go = LocalNavigator.current

    Box(Modifier.fillMaxSize().background(colours.page)) {
        Column(Modifier.statusBarsPadding().then(if (start != null) Modifier.navigationBarsPadding() else Modifier)) {
            if (start == null) {
                TabTopBar("Transactions", { go.open(Screen.Search) }, { go.open(Screen.Settings) })
            } else {
                Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconAction(R.drawable.ic_back, "Back", { go.back() })
                    Words("Transactions", Type.titleSection, modifier = Modifier.padding(start = 4.dp))
                }
            }
            val window = LocalWindow.current
            Loaded(state, { Column(Modifier.readable()) { FiltersSkeleton(); RowBlocks(6) } }) { now ->
                Row {
                    if (window.showsFilters) {
                        FilterPanel(now, model) { open = Open.DATES }
                        Box(Modifier.width(1.dp).fillMaxHeight().background(colours.rule))
                    }
                    Column(Modifier.weight(1f)) {
                        Filters(now, model, withChips = !window.showsFilters) { open = it }
                        if (now.filter.isNarrowed && now.totals.isNotEmpty()) Box(Modifier.readable()) { Summary(now.totals.values, now.filter.direction, now.filter.dates?.let { periodName(it, now.today) }) }
                        val list: @Composable () -> Unit = {
                            PaymentList(
                                rows, now.totals, now.today, now.filter.direction, withAccount = now.filter.accounts.size != 1, shows = now.filter,
                                empty = {
                                    if (now.filter == Filter()) EmptyState(R.drawable.ic_empty, "No payments yet", "Add your first payment with the plus button.")
                                    else EmptyState(R.drawable.ic_search, "Nothing matches these filters", "Try fewer filters, or other dates.", "Clear filters") { model.change { Filter() } }
                                },
                            )
                        }
                        // Only the main list. One opened from elsewhere shows what was asked for.
                        if (start == null) PullToCheck { list() } else list()
                    }
                }
            }
        }
    }
    val now = state ?: return
    when (open) {
        Open.CATEGORY -> {
            val shown = now.categories.filter { !it.isArchived || it.id in now.filter.categories }
            ChoicesSheet("Category", shown.map { it.id to it.name }, now.filter.categories, model.live(Repository::categoryCounts), { picked -> model.live { r, f -> r.count(f.copy(categories = picked)) } }, { open = null }) { picked -> model.change { it.copy(categories = picked) } }
        }
        Open.BANK -> ChoicesSheet("Bank or card", now.accounts.map { it.id to it.name }, now.filter.accounts, model.live(Repository::accountCounts), { picked -> model.live { r, f -> r.count(f.copy(accounts = picked)) } }, { open = null }) { picked -> model.change { it.copy(accounts = picked) } }
        Open.APP -> ChoicesSheet("Payment app", PaidWith.entries.map { it.name to it.label }, now.filter.apps.map { it.name }.toSet(), model.live(Repository::appCounts), { picked -> model.live { r, f -> r.count(f.copy(apps = picked.map(PaidWith::valueOf).toSet())) } }, { open = null }) { picked ->
            model.change { it.copy(apps = picked.map(PaidWith::valueOf).toSet()) }
        }
        Open.DATES -> DatesSheet(now, model) { open = null }
        null -> {}
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Filters(state: PaymentsState, model: PaymentsModel, withChips: Boolean, onOpen: (Open) -> Unit) {
    val filter = state.filter
    Column(Modifier.readable().padding(horizontal = 16.dp).padding(bottom = 8.dp)) {
        Segments(Direction.entries, filter.direction, { it.label }, { d -> model.change { it.copy(direction = d) } })
        if (withChips) FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip("Category", filter.categories.mapNotNull { id -> state.categories.find { it.id == id }?.name }, "categories", { onOpen(Open.CATEGORY) }) { model.change { it.copy(categories = emptySet()) } }
            FilterChip("Bank", filter.accounts.mapNotNull { id -> state.accounts.find { it.id == id }?.name }, "banks", { onOpen(Open.BANK) }) { model.change { it.copy(accounts = emptySet()) } }
            FilterChip("App", filter.apps.map { it.label }, "apps", { onOpen(Open.APP) }) { model.change { it.copy(apps = emptySet()) } }
            FilterChip("Dates", listOfNotNull(filter.dates?.let { periodName(it, state.today) }), "dates", { onOpen(Open.DATES) }) { model.change { it.copy(dates = null) } }
        }
    }
}

/** All filters in view, beside the list. A tick changes the list at once, so there is nothing to confirm. */
@Composable
private fun FilterPanel(state: PaymentsState, model: PaymentsModel, onDates: () -> Unit) {
    val filter = state.filter
    val categories by remember { model.live(Repository::categoryCounts) }.collectAsStateWithLifecycle(emptyMap())
    val accounts by remember { model.live(Repository::accountCounts) }.collectAsStateWithLifecycle(emptyMap())
    val apps by remember { model.live(Repository::appCounts) }.collectAsStateWithLifecycle(emptyMap())
    Column(Modifier.width(240.dp).fillMaxHeight().background(colours.surface).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        SectionHeader("Filters", if (filter.isNarrowed) "Clear" else null) { model.change { Filter(it.direction) } }
        FilterGroup("Dates")
        ListItem(R.drawable.ic_calendar, filter.dates?.let { periodName(it, state.today) } ?: "Any day", onClick = onDates)
        FilterGroup("Bank or card")
        for (a in state.accounts.filter { !it.isArchived || it.id in filter.accounts }) {
            ChoiceRow(a.name, a.id in filter.accounts, { model.change { it.copy(accounts = it.accounts.toggle(a.id)) } }, many = true, count = accounts[a.id] ?: 0)
        }
        FilterGroup("Payment app")
        for (app in PaidWith.entries) ChoiceRow(app.label, app in filter.apps, { model.change { it.copy(apps = it.apps.toggle(app)) } }, many = true, count = apps[app.name] ?: 0)
        FilterGroup("Category")
        for (c in state.categories.filter { !it.isArchived || it.id in filter.categories }.sortedByDescending { categories[it.id] ?: 0 }) {
            ChoiceRow(c.name, c.id in filter.categories, { model.change { it.copy(categories = it.categories.toggle(c.id)) } }, many = true, count = categories[c.id] ?: 0)
        }
    }
}

private fun <T> Set<T>.toggle(item: T): Set<T> = if (item in this) this - item else this + item

@Composable
private fun FilterGroup(title: String) = Words(title, Type.labelMedium, colours.textSecondary, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp).semantics { heading() })

/** A chosen filter takes the chip's name, and the same tap removes it. */
@Composable
private fun FilterChip(name: String, chosen: List<String>, plural: String, onOpen: () -> Unit, onClear: () -> Unit) {
    if (chosen.isEmpty()) Chip(name, false, onOpen, label = "Filter by ${name.lowercase()}")
    else {
        val text = chosen.singleOrNull() ?: "${chosen.size} $plural"
        Chip(text, true, onClear, R.drawable.ic_close, label = "Remove filter: $text")
    }
}

@Composable
fun Summary(totals: Collection<Bucket>, direction: Direction, dates: String?) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Words(payments(totals.sumOf { it.count }) + dates?.let { ", $it" }.orEmpty(), Type.bodyStrong, modifier = Modifier.weight(1f))
        // A mixed list also holds income and moves, so the amount says what it is.
        val amount = if (direction == Direction.IN) signedRupees(totals.sumOf { it.cameIn }) else rupees(totals.sumOf { it.spent })
        Words(if (direction == Direction.ALL) "$amount spent" else amount, Type.figuresRow, if (direction == Direction.IN) colours.textIn else colours.textInk)
    }
}

@Composable
fun PaymentList(
    rows: LazyPagingItems<ListRow>, totals: Map<String, Bucket>, today: LocalDate, direction: Direction, withAccount: Boolean = true, monthly: Boolean = false,
    /** Another filter or search starts at the top. Coming back to the same one keeps your place. */
    shows: Any, empty: @Composable () -> Unit,
) {
    val go = LocalNavigator.current
    val loading = rows.loadState.refresh is LoadState.Loading
    if (rows.itemCount == 0) {
        // It scrolls, so it can also be pulled down.
        if (loading) LoadingRows() else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = LocalBottomSpace.current)) { empty() }
        return
    }
    val place = rememberSaveable(shows.toString(), saver = LazyListState.Saver) { LazyListState() }
    val window = LocalWindow.current
    val columns = window.hasWideRows && LocalDensity.current.fontScale <= 1.3f
    val shown = (go.chosen as? Screen.Payment)?.id
    LazyColumn(Modifier.fillMaxHeight().readable(), place, contentPadding = PaddingValues(bottom = LocalBottomSpace.current)) {
        items(
            rows.itemCount,
            key = rows.itemKey { if (it is ListRow.Heading) it.bucket else (it as ListRow.Line).line.id },
            contentType = rows.itemContentType { it is ListRow.Heading },
        ) { i ->
            when (val row = rows[i]) {
                is ListRow.Heading -> Column {
                    if (i > 0) Rule()
                    val total = totals[row.bucket]?.let { if (direction == Direction.IN) signedRupees(it.cameIn) else rupees(it.spent) }
                    DayHeader(if (monthly) monthName(LocalDate.parse(row.bucket + "-01")) else dayName(LocalDate.parse(row.bucket), today), total)
                }
                is ListRow.Line -> Column(Modifier.background(colours.surface)) {
                    Rule(if (i == 0 || rows.peek(i - 1) is ListRow.Heading) 0.dp else 68.dp)
                    PaymentRow(row.line, today, { go.open(Screen.Payment(row.line.id)) }, withDay = monthly, withAccount = withAccount, chosen = row.line.id == shown, columns = columns)
                    if (i == rows.itemCount - 1) Rule()
                }
                null -> {}
            }
        }
    }
}

@Composable
private fun ChoicesSheet(title: String, choices: List<Pair<String, String>>, start: Set<String>, counts: Flow<Map<String?, Int>>, countFor: (Set<String>) -> Flow<Int>, onClose: () -> Unit, onApply: (Set<String>) -> Unit) {
    var picked by remember { mutableStateOf(start) }
    val found by counts.collectAsStateWithLifecycle(emptyMap())
    val total by remember(picked) { countFor(picked) }.collectAsStateWithLifecycle(0)
    Sheet(
        title, onClose, if (picked.isNotEmpty()) "Clear" else null, { picked = emptySet() },
        button = {
            val text = when {
                picked.isNotEmpty() -> "Show ${payments(total)}"
                start.isNotEmpty() -> "Show all"
                else -> "Choose one to continue"
            }
            BottomButton(text, { onApply(picked); onClose() }, enabled = picked.isNotEmpty() || start.isNotEmpty())
        },
    ) {
        for ((id, name) in choices.sortedByDescending { found[it.first] ?: 0 }) {
            ChoiceRow(name, id in picked, { picked = if (id in picked) picked - id else picked + id }, many = true, count = found[id] ?: 0)
        }
    }
}

@Composable
private fun DatesSheet(state: PaymentsState, model: PaymentsModel, onClose: () -> Unit) {
    DateRangeSheet(state.filter.dates, state.today, state.choices.calendar, { dates -> model.live { r, f -> r.count(f.copy(dates = dates)) } }, onClose) { dates -> model.change { it.copy(dates = dates) } }
}
