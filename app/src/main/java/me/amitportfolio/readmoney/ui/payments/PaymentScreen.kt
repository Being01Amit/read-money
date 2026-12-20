package me.amitportfolio.readmoney.ui.payments

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.Session
import me.amitportfolio.readmoney.core.AccountType
import me.amitportfolio.readmoney.core.CategoryKind
import me.amitportfolio.readmoney.core.Confidence
import me.amitportfolio.readmoney.core.PaymentLine
import me.amitportfolio.readmoney.core.PaymentStatus
import me.amitportfolio.readmoney.core.PaymentType
import me.amitportfolio.readmoney.core.dayName
import me.amitportfolio.readmoney.core.money
import me.amitportfolio.readmoney.core.rupees
import me.amitportfolio.readmoney.data.Account
import me.amitportfolio.readmoney.data.CapturedAlert
import me.amitportfolio.readmoney.data.Category
import me.amitportfolio.readmoney.data.Draft
import me.amitportfolio.readmoney.data.LastTime
import me.amitportfolio.readmoney.data.Linked
import me.amitportfolio.readmoney.data.RUPEES
import me.amitportfolio.readmoney.ui.LocalNavigator
import me.amitportfolio.readmoney.ui.LocalSession
import me.amitportfolio.readmoney.ui.Screen
import me.amitportfolio.readmoney.ui.alerts.OriginalAlert
import me.amitportfolio.readmoney.ui.components.EmptyState
import me.amitportfolio.readmoney.ui.components.Gap
import me.amitportfolio.readmoney.ui.components.IconAction
import me.amitportfolio.readmoney.ui.components.InnerScreen
import me.amitportfolio.readmoney.ui.components.ListItem
import me.amitportfolio.readmoney.ui.components.Loaded
import me.amitportfolio.readmoney.ui.components.LocalMessages
import me.amitportfolio.readmoney.ui.components.Panel
import me.amitportfolio.readmoney.ui.components.PaymentRow
import me.amitportfolio.readmoney.ui.components.PaymentSkeleton
import me.amitportfolio.readmoney.ui.components.Rule
import me.amitportfolio.readmoney.ui.components.Ruled
import me.amitportfolio.readmoney.ui.components.SectionHeader
import me.amitportfolio.readmoney.ui.components.Tag
import me.amitportfolio.readmoney.ui.components.Words
import me.amitportfolio.readmoney.ui.components.amountOf
import me.amitportfolio.readmoney.ui.components.categoryIcon
import me.amitportfolio.readmoney.ui.components.timeOf
import me.amitportfolio.readmoney.ui.components.titleOf
import me.amitportfolio.readmoney.ui.screenModel
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours

data class PaymentState(val line: PaymentLine?, val lastTime: LastTime?, val categories: List<Category>, val accounts: List<Account>, val today: LocalDate, val alerts: List<CapturedAlert> = emptyList(), val linked: Linked = Linked(null, emptyList()))

class PaymentModel(session: Session, private val id: String) : ViewModel() {
    val repository = session.repository
    val state = combine(repository.line(id), repository.categories(), repository.accounts()) { line, categories, accounts ->
        PaymentState(line, line?.takeIf { it.type == PaymentType.EXPENSE }?.let { repository.lastTime(it) }, categories, accounts, repository.today)
    }.combine(combine(repository.capture.alertsOf(id), repository.linked(id), ::Pair)) { state, (alerts, linked) -> state.copy(alerts = alerts, linked = linked) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Saves one change at once and hands back how it was, so it can be undone. */
    fun change(how: (Draft) -> Draft, onSaved: (before: Draft) -> Unit) {
        viewModelScope.launch {
            val before = repository.draft(id) ?: return@launch
            repository.save(how(before), id)
            onSaved(before)
        }
    }
}

private enum class Part { CATEGORY, TYPE, ACCOUNT, OTHER_ACCOUNT, APP, SHOP, MOVE, LINK }

/** A category you just chose, until you say whether it is for every payment to this shop. */
private data class Chosen(val category: Category, val before: Draft, val usual: String?)

@Composable
fun PaymentScreen(id: String) {
    val model = screenModel { PaymentModel(it, id) }
    val state by model.state.collectAsStateWithLifecycle()
    val go = LocalNavigator.current
    val messages = LocalMessages.current
    val session = LocalSession.current
    var part by rememberSaveable { mutableStateOf<Part?>(null) }
    var chosen by remember { mutableStateOf<Chosen?>(null) }
    val scope = rememberCoroutineScope()
    val now = state
    val line = now?.line

    InnerScreen("Payment", { go.back() }, actions = {
        if (line != null) {
            IconAction(R.drawable.ic_edit, "Edit", { go.open(Screen.PaymentForm(id)) })
            IconAction(R.drawable.ic_delete, "Delete", {
                go.back()
                session.launch { delete(id) }
                messages.show("${titleOf(line)}, ${money(line.amountMinor, line.currencyCode)} deleted", "Undo") { session.launch { undoDelete(id) } }
            })
        }
    }) {
        Loaded(now, { PaymentSkeleton() }) { now ->
            Column {
            if (line == null) EmptyState(R.drawable.ic_info, "This payment no longer exists", "It was deleted from this phone.")
            else Details(now, line, { go.open(Screen.Payment(it)) }, { part = it }) {
                go.back()
                session.launch { capture.notAPayment(id) }
                messages.show("Not counted", "Undo") { session.launch { capture.undoNotAPayment(id) } }
            }
            }
        }
    }

    if (line == null) return
    val close = { part = null }
    fun apply(message: String, how: (Draft) -> Draft) = model.change(how) { before -> messages.show(message, "Undo") { session.launch { save(before, id) } } }
    val isIncome = line.type == PaymentType.INCOME
    when (part) {
        Part.CATEGORY -> CategorySheet(
            "Category for ${titleOf(line)}",
            now.categories.filter { (it.kind == CategoryKind.INCOME) == isIncome && (!it.isArchived || it.id == line.categoryId) },
            line.categoryId, close, { go.open(Screen.CategoryForm(income = isIncome)) },
        ) { c ->
            model.change({ it.copy(categoryId = c.id) }) { before ->
                val shop = line.merchantId
                if (shop == null || c.id == line.categoryId) messages.show("Saved under ${c.name}", "Undo") { session.launch { save(before, id) } }
                else scope.launch {
                    val usual = model.repository.usualCategory(shop)
                    if (usual == c.id) messages.show("Saved under ${c.name}", "Undo") { session.launch { save(before, id) } } else chosen = Chosen(c, before, usual)
                }
            }
        }
        Part.TYPE -> TypeSheet(line.type, close) { type ->
            if (type != line.type) apply("Changed to ${type.label}") { d -> d.copy(type = type, categoryId = d.categoryId.takeIf { (type == PaymentType.INCOME) == isIncome }) }
        }
        Part.ACCOUNT -> AccountSheet(line.type.accountLabel, now.accounts, line.accountId, close) { a -> apply("Account changed") { it.copy(accountId = a?.id) } }
        Part.OTHER_ACCOUNT -> AccountSheet("Moved to", now.accounts, line.counterAccountId, close) { a -> apply("Account changed") { it.copy(counterAccountId = a?.id) } }
        Part.APP -> AppSheet(line.paidWith, close) { app -> apply("Paid with ${app.label}") { it.copy(paidWith = app) } }
        Part.SHOP -> ShopAndNoteSheet(line.merchantName.orEmpty(), line.note.orEmpty(), { model.repository.shopsLike(it) }, close) { shop, note -> apply("Saved") { it.copy(shop = shop, note = note) } }
        Part.MOVE -> AccountSheet("Moved to", now.accounts.filter { it.id != line.accountId }, null, close) { a ->
            apply("Counted as a move") { it.copy(type = PaymentType.TRANSFER, categoryId = null, counterAccountId = a?.id) }
        }
        Part.LINK -> {
            val isRefund = line.type == PaymentType.REFUND
            LinkSheet(if (isRefund) "Which payment was refunded?" else "Which refund belongs to this?", { model.repository.refundChoices(id) }, now.today, close) { other ->
                val (refund, original) = if (isRefund) id to other.id else other.id to id
                session.launch { linkRefund(refund, original) }
                messages.show("Refund linked", "Undo") { session.launch { linkRefund(refund, null) } }
            }
        }
        null -> {}
    }
    chosen?.let { c ->
        val finish = { always: Boolean ->
            chosen = null
            val shop = line.merchantId
            if (always && shop != null) session.launch { learn(shop, c.category.id) }
            messages.show("Saved under ${c.category.name}", "Undo") {
                session.launch {
                    save(c.before, id)
                    if (always && shop != null) learn(shop, c.usual)
                }
            }
        }
        RememberSheet(titleOf(line), c.category.name, { finish(false) }, finish)
    }
}

/** Why the app saved this, in words that match what it checked. */
private fun why(state: PaymentState, line: PaymentLine): String {
    val sure = state.alerts.any { it.confidence == Confidence.HIGH }
    val first = if (state.alerts.size > 1) "${if (state.alerts.size == 2) "Two" else state.alerts.size.toString()} alerts describe this payment. " else ""
    return first + when {
        line.currencyCode != RUPEES -> "It was paid in another currency, so it waits for its rupee amount."
        line.status == PaymentStatus.HELD -> "It may be the same as another payment, so it is left out of your totals until you choose."
        sure -> "The amount, direction and account were clear, so it was saved without asking."
        else -> "The amount and direction were clear, but the wording or the account was not known, so it was marked for a check."
    }
}

@Composable
private fun Details(state: PaymentState, line: PaymentLine, onPayment: (String) -> Unit, onOpen: (Part) -> Unit, onReject: () -> Unit) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp).semantics(mergeDescendants = true) {}) {
        val comesIn = line.type == PaymentType.INCOME || line.type == PaymentType.REFUND
        Words(titleOf(line), Type.titleSection)
        Words(amountOf(line), Type.amountHero, if (comesIn) colours.textIn else colours.textInk)
        val year = if (line.localDate.year == state.today.year) " ${line.localDate.year}" else ""
        Words("${dayName(line.localDate, state.today)}$year, ${timeOf(line)}", Type.bodyLarge, colours.textSecondary)
        if (line.status != PaymentStatus.CONFIRMED) {
            Gap(8.dp)
            Tag(if (line.status == PaymentStatus.HELD) "On hold, not counted" else "Needs review")
        }
    }
    val account = state.accounts.find { it.id == line.accountId }
    Panel {
        if (line.type != PaymentType.TRANSFER) {
            ListItem(categoryIcon(line.categoryIcon), line.categoryName ?: "Uncategorised", "Category") { onOpen(Part.CATEGORY) }
            Rule(56.dp)
        }
        ListItem(R.drawable.ic_list, line.type.label, "Type") { onOpen(Part.TYPE) }
        Rule(56.dp)
        ListItem(accountIcon(account?.type), accountText(account), line.type.accountLabel) { onOpen(Part.ACCOUNT) }
        Rule(56.dp)
        if (line.type == PaymentType.TRANSFER) {
            val other = state.accounts.find { it.id == line.counterAccountId }
            ListItem(accountIcon(other?.type), accountText(other), "Moved to") { onOpen(Part.OTHER_ACCOUNT) }
            Rule(56.dp)
        } else if (account?.type != AccountType.CASH && line.type != PaymentType.INCOME) {
            ListItem(R.drawable.ic_tap, line.paidWith.label, "Paid with") { onOpen(Part.APP) }
            Rule(56.dp)
        }
        ListItem(R.drawable.ic_edit, line.note ?: "Add a note", if (line.note == null) "Shop and note" else "Note") { onOpen(Part.SHOP) }
    }
    if (state.lastTime != null) {
        Gap(12.dp)
        Panel { ListItem(R.drawable.ic_calendar, "${rupees(state.lastTime.amountMinor)} on ${dayName(state.lastTime.localDate, state.today)}", "Last time here") }
    }
    val refunds = listOfNotNull(state.linked.original) + state.linked.refunds
    if (refunds.isNotEmpty()) {
        SectionHeader(if (state.linked.original != null) "Refund for" else if (refunds.size == 1) "Refund" else "Refunds")
        Panel { Ruled(refunds) { other -> PaymentRow(other, state.today, { onPayment(other.id) }, withDay = true) } }
    }
    if (state.alerts.isNotEmpty()) {
        SectionHeader("Why this was recorded")
        Panel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Words(why(state, line), Type.bodyLarge)
                for (a in state.alerts) OriginalAlert(a)
            }
        }
    }
    val canLink = line.currencyCode == RUPEES && (line.type == PaymentType.REFUND && state.linked.original == null || line.type == PaymentType.EXPENSE)
    if (state.alerts.isNotEmpty() || canLink) {
        SectionHeader("Is something wrong?")
        Panel {
            if (line.type == PaymentType.EXPENSE) {
                ListItem(R.drawable.ic_transfer, "This was a move between my accounts", "It will no longer count as spending") { onOpen(Part.MOVE) }
                Rule(56.dp)
            }
            if (canLink) ListItem(R.drawable.ic_refund, if (line.type == PaymentType.REFUND) "Link to its payment" else "Link a refund", if (line.type == PaymentType.REFUND) "Show what this money came back for" else "Show money that came back for this") { onOpen(Part.LINK) }
            if (state.alerts.isNotEmpty()) {
                if (canLink) Rule(56.dp)
                ListItem(R.drawable.ic_close, "This is not a payment", "Remove it and ignore this alert") { onReject() }
            }
        }
    }
}
