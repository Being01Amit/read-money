package me.amitportfolio.readmoney.ui.alerts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.Session
import me.amitportfolio.readmoney.core.AlertReader
import me.amitportfolio.readmoney.core.CategoryKind
import me.amitportfolio.readmoney.core.Origin
import me.amitportfolio.readmoney.core.PaidWith
import me.amitportfolio.readmoney.core.PaymentLine
import me.amitportfolio.readmoney.core.PaymentType
import me.amitportfolio.readmoney.core.dayName
import me.amitportfolio.readmoney.core.rupees
import me.amitportfolio.readmoney.data.Capture
import me.amitportfolio.readmoney.data.Category
import me.amitportfolio.readmoney.data.Review
import me.amitportfolio.readmoney.data.ReviewReason
import me.amitportfolio.readmoney.data.UNCATEGORISED
import me.amitportfolio.readmoney.ui.LocalNavigator
import me.amitportfolio.readmoney.ui.LocalPane
import me.amitportfolio.readmoney.ui.LocalSession
import me.amitportfolio.readmoney.ui.LocalWindow
import me.amitportfolio.readmoney.ui.Pane
import me.amitportfolio.readmoney.ui.Screen
import me.amitportfolio.readmoney.ui.components.AppButton
import me.amitportfolio.readmoney.ui.components.AppTextField
import me.amitportfolio.readmoney.ui.components.ButtonKind
import me.amitportfolio.readmoney.ui.components.Chip
import me.amitportfolio.readmoney.ui.components.EmptyState
import me.amitportfolio.readmoney.ui.components.Gap
import me.amitportfolio.readmoney.ui.components.InnerScreen
import me.amitportfolio.readmoney.ui.components.ListItem
import me.amitportfolio.readmoney.ui.components.LoadingRows
import me.amitportfolio.readmoney.ui.components.LocalMessages
import me.amitportfolio.readmoney.ui.components.Panel
import me.amitportfolio.readmoney.ui.components.PaymentRow
import me.amitportfolio.readmoney.ui.components.Rule
import me.amitportfolio.readmoney.ui.components.Ruled
import me.amitportfolio.readmoney.ui.components.TextAction
import me.amitportfolio.readmoney.ui.components.Words
import me.amitportfolio.readmoney.ui.components.amountOf
import me.amitportfolio.readmoney.ui.components.timeOf
import me.amitportfolio.readmoney.ui.components.titleOf
import me.amitportfolio.readmoney.ui.payments.CategorySheet
import me.amitportfolio.readmoney.ui.payments.RememberSheet
import me.amitportfolio.readmoney.ui.screenModel
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours

data class ReviewState(
    val item: Review?,
    /** Which one this is, counting those already settled on this visit. */
    val number: Int, val total: Int, val categories: List<Category>, val usual: List<Category>, val today: LocalDate,
    /** All that wait, in the order they come. */
    val waiting: List<Review> = emptyList(),
)

class ReviewModel(session: Session) : ViewModel() {
    private val repository = session.repository
    private val done = MutableStateFlow(0)
    private val later = MutableStateFlow<List<String>>(emptyList())
    private val picked = MutableStateFlow<String?>(null)

    val state = combine(repository.capture.reviews(), repository.categories(), repository.categoryUse(PaymentType.EXPENSE, repository.today.minusDays(90)), later, done) { items, categories, use, later, done ->
        // Those put off come round again at the end.
        val next = items.filter { it.id !in later } + later.mapNotNull { id -> items.find { it.id == id } }
        val open = categories.filter { !it.isArchived }
        val usual = open.filter { it.kind == CategoryKind.EXPENSE && it.id != UNCATEGORISED }.sortedWith(compareByDescending<Category> { use[it.id] ?: 0 }.thenBy { it.sortOrder }).take(5)
        ReviewState(next.firstOrNull(), done + 1, done + items.size, open, usual, repository.today, next)
    }.combine(picked) { state, picked -> state.copy(item = state.waiting.find { it.id == picked } ?: state.item) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun settle(job: suspend Capture.() -> Unit) {
        viewModelScope.launch {
            repository.capture.job()
            done.update { it + 1 }
        }
    }

    fun later(id: String) {
        picked.value = null
        later.update { (it - id) + id }
    }

    /** For the list beside the question, where any of them can come first. */
    fun pick(id: String) {
        picked.value = id
    }

    suspend fun usualCategory(merchantId: String) = repository.usualCategory(merchantId)
}

/** A shop shown as a few capitals, such as NTB. */
private fun isCode(name: String?) = name != null && Regex("""[A-Z0-9]{2,5}""").matches(name)

@Composable
fun ReviewScreen() {
    val model = screenModel { ReviewModel(it) }
    val state by model.state.collectAsStateWithLifecycle()
    val go = LocalNavigator.current
    val now = state
    if (LocalWindow.current.hasTwoPanes && now?.item != null) {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(0.42f)) { CompositionLocalProvider(LocalPane provides Pane.LIST) { Waiting(now, now.item) { model.pick(it) } } }
            Box(Modifier.width(1.dp).fillMaxHeight().background(colours.rule))
            Box(Modifier.weight(0.58f)) { CompositionLocalProvider(LocalPane provides Pane.DETAIL) { Question(now, model) } }
        }
    } else Question(now, model)
}

/** What still needs a look. */
@Composable
private fun Waiting(state: ReviewState, shown: Review, onPick: (String) -> Unit) {
    val go = LocalNavigator.current
    InnerScreen("To review", { go.back() }) {
        Panel {
            Ruled(state.waiting) { item ->
                val chosen = item.id == shown.id
                when (item) {
                    is Review.OfPayment -> PaymentRow(item.line, state.today, { onPick(item.id) }, withDay = true, chosen = chosen)
                    is Review.OfAlert -> ListItem(channelIcon(item.alert.channel), "Amount not shown", sourceOf(item.alert) + ", " + whenWas(Instant.ofEpochMilli(item.alert.postedAt), state.today), chosen = chosen) { onPick(item.id) }
                }
            }
        }
    }
}

@Composable
private fun Question(now: ReviewState?, model: ReviewModel) {
    val go = LocalNavigator.current
    when (val item = now?.item) {
        null -> InnerScreen("Review", { go.back() }) {
            if (now == null) LoadingRows() else EmptyState(R.drawable.ic_check, "All caught up", "New payments that need a check will appear here.", "Back to Home") { go.select(0) }
        }
        // Each one starts fresh, with nothing typed or chosen for the one before.
        else -> key(item.id) {
            when (item) {
                is Review.OfAlert -> MissingAmount(now, item, model)
                is Review.OfPayment -> when (item.reason) {
                    ReviewReason.DUPLICATE, ReviewReason.TWICE -> if (item.other != null) OneOrTwo(now, item, item.other, model) else Unsure(now, item, model)
                    ReviewReason.MOVE -> if (item.other != null) Move(now, item, item.other, model) else Unsure(now, item, model)
                    ReviewReason.FOREIGN -> Foreign(now, item, model)
                    ReviewReason.UNSURE -> if (isCode(item.line.merchantName)) NameTheShop(now, item, model) else Unsure(now, item, model)
                }
            }
        }
    }
}

@Composable
private fun Frame(state: ReviewState, item: Review, model: ReviewModel, buttons: @Composable () -> Unit, content: @Composable () -> Unit) {
    val go = LocalNavigator.current
    InnerScreen(
        "Review ${state.number} of ${state.total}", { go.back() }, actions = { if (state.number < state.total) TextAction("Later", { model.later(item.id) }) },
        bottom = { Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { buttons() } },
    ) {
        content()
        val alerts = when (item) { is Review.OfAlert -> listOf(item.alert); is Review.OfPayment -> item.alerts }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { for (a in alerts) OriginalAlert(a) }
    }
}

@Composable
private fun EditAndReject(line: PaymentLine, model: ReviewModel, edit: Boolean = true) {
    val go = LocalNavigator.current
    val messages = LocalMessages.current
    val session = LocalSession.current
    if (edit) AppButton("Edit details", { go.open(Screen.PaymentForm(line.id)) }, Modifier.fillMaxWidth(), ButtonKind.SECONDARY)
    AppButton("Not a payment", {
        model.settle { notAPayment(line.id) }
        messages.show("Not counted", "Undo") { session.launch { capture.undoNotAPayment(line.id) } }
    }, Modifier.fillMaxWidth(), ButtonKind.TEXT)
}

@Composable
private fun Head(line: PaymentLine, today: LocalDate) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp).semantics(mergeDescendants = true) {}) {
        Words(titleOf(line), Type.titleSection)
        Words(amountOf(line), Type.amountHero, if (line.type == PaymentType.INCOME || line.type == PaymentType.REFUND) colours.textIn else colours.textInk)
        val day = if (line.localDate == today) "Today" else dayName(line.localDate, today)
        val from = line.accountName?.let { if (line.type == PaymentType.INCOME || line.type == PaymentType.REFUND) ", to $it" else ", from $it" } ?: ", account not known"
        val app = when (line.paidWith) { PaidWith.UNKNOWN -> ". App not known"; PaidWith.NO_APP -> ""; else -> " with ${line.paidWith.label}" }
        Words("$day, ${timeOf(line)}$from" + if (line.type == PaymentType.EXPENSE) app else "", Type.bodyLarge, colours.textSecondary)
    }
}

@Composable
private fun Question(title: String, text: String? = null, content: @Composable () -> Unit = {}) {
    Panel {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Words(title, Type.titleSection)
            if (text != null) Words(text, Type.bodyLarge, colours.textSecondary)
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Unsure(state: ReviewState, item: Review.OfPayment, model: ReviewModel) {
    val line = item.line
    val go = LocalNavigator.current
    val session = LocalSession.current
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    var all by rememberSaveable { mutableStateOf(false) }
    var remember by rememberSaveable { mutableStateOf(false) }
    val asksCategory = line.type == PaymentType.EXPENSE && (line.categoryId == null || line.categoryId == UNCATEGORISED)
    val category = state.categories.find { it.id == chosen }
    Frame(state, item, model, {
        AppButton(if (asksCategory && chosen == null) "Confirm without a category" else "Confirm", { if (category != null && line.merchantId != null) remember = true else model.settle { confirm(line.id, chosen) } }, Modifier.fillMaxWidth())
        EditAndReject(line, model)
    }) {
        Head(line, state.today)
        if (asksCategory) {
            Question("What was this for?") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val shown = if (category == null || category in state.usual) state.usual else state.usual.dropLast(1) + category
                    for (c in shown) Chip(c.name, c.id == chosen, { chosen = c.id.takeIf { it != chosen } }, role = Role.RadioButton)
                    Chip("All categories", false, { all = true }, R.drawable.ic_expand)
                }
            }
        } else Question("Is this right?", "The amount and direction were clear, but the app has not seen this wording before.")
    }
    if (all) CategorySheet("What was this for?", state.categories.filter { it.kind == CategoryKind.EXPENSE }, chosen, { all = false }, { go.open(Screen.CategoryForm()) }) { chosen = it.id }
    if (remember && category != null) {
        val finish = { always: Boolean ->
            remember = false
            if (always) session.launch { learn(line.merchantId!!, category.id) }
            model.settle { confirm(line.id, category.id) }
        }
        RememberSheet(titleOf(line), category.name, { remember = false }) { finish(it) }
    }
}

@Composable
private fun NameTheShop(state: ReviewState, item: Review.OfPayment, model: ReviewModel) {
    val line = item.line
    var name by rememberSaveable { mutableStateOf("") }
    Frame(state, item, model, {
        AppButton(if (name.isBlank()) "Confirm as ${line.merchantName}" else "Confirm", {
            model.settle { if (name.isNotBlank()) nameShop(line.id, name); confirm(line.id) }
        }, Modifier.fillMaxWidth())
        EditAndReject(line, model)
    }) {
        Head(line, state.today)
        Question("What shop is this?", "The bank shortens shop names to a few letters.") {
            AppTextField("Shop name", name, { name = it.take(60) }, hint = "Type the shop’s name", help = "Used for ${line.merchantName} from now on", done = {})
        }
    }
}

@Composable
private fun OneOrTwo(state: ReviewState, item: Review.OfPayment, other: PaymentLine, model: ReviewModel) {
    val line = item.line
    val held = item.reason == ReviewReason.DUPLICATE
    val minutes = Duration.between(other.occurredAt, line.occurredAt).abs().toMinutes()
    val apart = when {
        minutes < 1 -> "at the same time"
        minutes == 1L -> "one minute apart"
        minutes < 60 -> "$minutes minutes apart"
        else -> "on the same day"
    }
    Frame(state, item, model, {
        AppButton("Same payment, count once", { model.settle { samePayment(line.id) } }, Modifier.fillMaxWidth())
        AppButton("Two payments, count both", { model.settle { confirm(line.id) } }, Modifier.fillMaxWidth(), ButtonKind.SECONDARY)
        EditAndReject(line, model, edit = false)
    }) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Words("Is this one payment or two?", Type.titleSection)
            val what = if (other.origin == Origin.TYPED) "You added a payment of the same amount yourself." else "Two alerts, the same amount, $apart."
            Words("$what " + if (held) "The second is left out of your totals until you choose." else "Both are counted until you choose.", Type.bodyLarge, colours.textSecondary)
        }
        Pair(other, line, state.today, "Already counted", if (held) "On hold" else "Also counted")
    }
}

@Composable
private fun Move(state: ReviewState, item: Review.OfPayment, other: PaymentLine, model: ReviewModel) {
    Frame(state, item, model, {
        AppButton("Yes, it was a move", { model.settle { isMove(item.line.id) } }, Modifier.fillMaxWidth())
        AppButton("No, count both", { model.settle { confirm(item.line.id) } }, Modifier.fillMaxWidth(), ButtonKind.SECONDARY)
        EditAndReject(item.line, model, edit = false)
    }) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Words("Did you move this between your accounts?", Type.titleSection)
            Words("${rupees(item.line.amountMinor)} left one of your accounts and arrived in another. A move is neither spending nor income.", Type.bodyLarge, colours.textSecondary)
        }
        Pair(other, item.line, state.today, "First alert", "Second alert")
    }
}

@Composable
private fun Pair(first: PaymentLine, second: PaymentLine, today: LocalDate, firstLabel: String, secondLabel: String) {
    val go = LocalNavigator.current
    Panel {
        for ((label, line) in listOf(firstLabel to first, secondLabel to second)) {
            if (line === second) Rule(16.dp)
            Words(label, Type.labelMedium, colours.textSecondary, Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp))
            PaymentRow(line, today, { go.open(Screen.Payment(line.id)) }, withDay = line.localDate != today)
        }
    }
    Gap(12.dp)
}

/** The typed rupees in paise, or null while it is not an amount. */
private fun paise(text: String): Long? = AlertReader.minor(text, 2)

@Composable
private fun AmountField(text: String, onChange: (String) -> Unit) {
    AppTextField("Amount in rupees", text, { onChange(it.filter { c -> c.isDigit() || c == '.' }.take(12)) }, hint = "For example, 450", keyboard = KeyboardType.Decimal, done = {})
}

@Composable
private fun Foreign(state: ReviewState, item: Review.OfPayment, model: ReviewModel) {
    val session = LocalSession.current
    var text by rememberSaveable { mutableStateOf("") }
    Frame(state, item, model, {
        AppButton("Save", {
            val amount = paise(text)!!
            model.settle { session.repository.run { draft(item.line.id)?.let { save(it.copy(amountMinor = amount), item.line.id) } } }
        }, Modifier.fillMaxWidth(), enabled = paise(text) != null)
        EditAndReject(item.line, model, edit = false)
    }) {
        Head(item.line, state.today)
        Question("How much was this in rupees?", "It is left out of your totals until you enter the amount your bank charged.") { AmountField(text) { text = it } }
    }
}

@Composable
private fun MissingAmount(state: ReviewState, item: Review.OfAlert, model: ReviewModel) {
    val messages = LocalMessages.current
    val session = LocalSession.current
    var text by rememberSaveable { mutableStateOf("") }
    Frame(state, item, model, {
        AppButton("Save payment", { val amount = paise(text)!!; model.settle { enterAmount(item.id, amount) } }, Modifier.fillMaxWidth(), enabled = paise(text) != null)
        AppButton("Not a payment", {
            model.settle { dismissAlert(item.id) }
            messages.show("Not counted", "Undo") { session.launch { capture.undoDismissAlert(item.id) } }
        }, Modifier.fillMaxWidth(), ButtonKind.TEXT)
    }) {
        Question("How much was this payment?", "Your bank reported it ${whenWas(Instant.ofEpochMilli(item.alert.postedAt), state.today)}, but the alert does not show the amount.") { AmountField(text) { text = it } }
    }
}
