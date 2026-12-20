package me.amitportfolio.readmoney.ui.payments

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.core.AccountType
import me.amitportfolio.readmoney.core.CalendarRules
import me.amitportfolio.readmoney.core.PaidWith
import me.amitportfolio.readmoney.core.PaymentType
import me.amitportfolio.readmoney.core.Period
import me.amitportfolio.readmoney.core.payments
import me.amitportfolio.readmoney.core.periodName
import me.amitportfolio.readmoney.data.Account
import me.amitportfolio.readmoney.data.Category
import me.amitportfolio.readmoney.ui.components.AppButton
import me.amitportfolio.readmoney.ui.components.AppTextField
import me.amitportfolio.readmoney.ui.components.BottomButton
import me.amitportfolio.readmoney.ui.components.ButtonKind
import me.amitportfolio.readmoney.ui.components.ChoiceRow
import me.amitportfolio.readmoney.ui.components.MonthCalendar
import me.amitportfolio.readmoney.ui.components.PaymentRow
import me.amitportfolio.readmoney.ui.components.Sheet
import me.amitportfolio.readmoney.ui.components.Words
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours
import me.amitportfolio.readmoney.core.PaymentLine

val PaymentType.label: String
    get() = when (this) {
        PaymentType.EXPENSE -> "Spent"
        PaymentType.INCOME -> "Received"
        PaymentType.TRANSFER -> "Moved"
        PaymentType.REFUND -> "Refund"
    }

/** What the account means for each type, so the form never says "Paid from" about money you received. */
val PaymentType.accountLabel: String
    get() = when (this) {
        PaymentType.EXPENSE -> "Paid from"
        PaymentType.INCOME -> "Received in"
        PaymentType.TRANSFER -> "Moved from"
        PaymentType.REFUND -> "Refunded to"
    }

@DrawableRes
fun accountIcon(type: AccountType?): Int = when (type) {
    AccountType.CREDIT_CARD -> R.drawable.ic_card
    AccountType.CASH -> R.drawable.ic_cash
    AccountType.WALLET -> R.drawable.ic_phone
    else -> R.drawable.ic_bank
}

/** "HDFC Bank, 1190" */
fun accountText(account: Account?): String = if (account == null) "Not known" else account.name + account.maskedDigits?.let { ", $it" }.orEmpty()

@Composable
fun TypeSheet(selected: PaymentType, onClose: () -> Unit, onPick: (PaymentType) -> Unit) {
    Sheet("Type", onClose) {
        val notes = mapOf(
            PaymentType.EXPENSE to "Counts as spending",
            PaymentType.INCOME to "Counts as money in",
            PaymentType.TRANSFER to "Between your own accounts, or a card bill. Not counted",
            PaymentType.REFUND to "Subtracted from spending",
        )
        for (type in PaymentType.entries) ChoiceRow(type.label, type == selected, { onPick(type); onClose() }, many = false, detail = notes[type])
    }
}

@Composable
fun CategorySheet(title: String, categories: List<Category>, selected: String?, onClose: () -> Unit, onNew: () -> Unit, onPick: (Category) -> Unit) {
    Sheet(title, onClose, "New category", { onClose(); onNew() }) {
        for (c in categories) ChoiceRow(c.name, c.id == selected, { onPick(c); onClose() }, many = false)
    }
}

/** Asked after you change a category, so one correction can serve every later payment to this shop. */
@Composable
fun RememberSheet(shop: String, category: String, onClose: () -> Unit, onChoose: (always: Boolean) -> Unit) {
    Sheet("Use this every time?", onClose) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Words("Put payments to $shop under $category from now on? You can still change any single payment.", Type.bodyLarge, colours.textSecondary)
            AppButton("From now on", { onChoose(true) }, Modifier.fillMaxWidth())
            AppButton("Only this payment", { onChoose(false) }, Modifier.fillMaxWidth(), ButtonKind.SECONDARY)
        }
    }
}

/** Earlier payments a refund may belong to, or refunds that may belong to a payment. */
@Composable
fun LinkSheet(title: String, find: suspend () -> List<PaymentLine>, today: LocalDate, onClose: () -> Unit, onPick: (PaymentLine) -> Unit) {
    var found by remember { mutableStateOf<List<PaymentLine>?>(null) }
    LaunchedEffect(Unit) { found = find() }
    Sheet(title, onClose) {
        val list = found ?: return@Sheet
        if (list.isEmpty()) Words("Nothing fits. A refund is never larger than its payment, and never comes before it.", Type.bodyLarge, colours.textSecondary, Modifier.padding(16.dp))
        for (line in list) PaymentRow(line, today, { onPick(line); onClose() }, withDay = true)
    }
}

@Composable
fun AccountSheet(title: String, accounts: List<Account>, selected: String?, onClose: () -> Unit, onPick: (Account?) -> Unit) {
    Sheet(title, onClose) {
        for (a in accounts.filter { !it.isArchived || it.id == selected }) ChoiceRow(accountText(a), a.id == selected, { onPick(a); onClose() }, many = false)
        ChoiceRow("Not known", selected == null, { onPick(null); onClose() }, many = false)
    }
}

@Composable
fun AppSheet(selected: PaidWith, onClose: () -> Unit, onPick: (PaidWith) -> Unit) {
    Sheet("Paid with", onClose) {
        for (app in PaidWith.entries) ChoiceRow(app.label, app == selected, { onPick(app); onClose() }, many = false)
    }
}

/** Shop and note together, with the shops you already use offered while you type. */
@Composable
fun ShopAndNoteSheet(shop: String, note: String, suggest: suspend (String) -> List<String>, onClose: () -> Unit, onDone: (String, String) -> Unit) {
    var typedShop by remember { mutableStateOf(shop) }
    var typedNote by remember { mutableStateOf(note) }
    var offers by remember { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(typedShop) { offers = suggest(typedShop).filter { !it.equals(typedShop.trim(), ignoreCase = true) } }
    val done = { onDone(typedShop, typedNote); onClose() }
    Sheet("Shop and note", onClose, button = { BottomButton("Done", done) }) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            AppTextField("Shop or person", typedShop, { typedShop = it.take(60) }, hint = "For example, Corner Tea Stall")
        }
        for (name in offers) ChoiceRow(name, false, { typedShop = name }, many = false)
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            AppTextField("Note", typedNote, { typedNote = it.take(200) }, hint = "Add a note", done = done)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhenSheet(start: LocalDateTime, today: LocalDate, rules: CalendarRules, onClose: () -> Unit, onDone: (LocalDateTime) -> Unit) {
    var day by remember { mutableStateOf(start.toLocalDate()) }
    val time = rememberTimePickerState(start.hour, start.minute, is24Hour = true)
    Sheet("When", onClose, button = { BottomButton("Done", { onDone(day.atTime(time.hour, time.minute)); onClose() }) }) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MonthCalendar(Period(day, day), today, rules, range = false) { day = it.from }
            Box(Modifier.align(Alignment.CenterHorizontally)) { TimeInput(time) }
        }
    }
}

/** The first tap starts a range, the second ends it. The button says what you will get. */
@Composable
fun DateRangeSheet(start: Period?, today: LocalDate, rules: CalendarRules, countOn: ((Period) -> Flow<Int>)?, onClose: () -> Unit, onApply: (Period?) -> Unit) {
    var picked by remember { mutableStateOf(start) }
    val counts = remember(picked) { picked?.let { p -> countOn?.invoke(p) } ?: flowOf(0) }
    val count by counts.collectAsStateWithLifecycle(0)
    val canClear = countOn != null
    Sheet(
        "Dates", onClose, if (picked != null && canClear) "Clear" else null, { picked = null },
        button = {
            val text = when {
                picked == null && start != null && canClear -> "Show all dates"
                picked == null -> "Choose a day to continue"
                countOn == null -> "Show report"
                else -> "Show " + payments(count)
            }
            BottomButton(text, { onApply(picked); onClose() }, enabled = picked != null || (start != null && canClear))
        },
    ) {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val p = picked
            val text = when {
                p == null -> "Tap the first day, then the last"
                p.days == 1 -> periodName(p, today) + ". Tap a later day for a range"
                else -> periodName(p, today) + ", ${p.days} days"
            }
            Words(text, Type.bodyStrong)
            MonthCalendar(picked, today, rules, range = true) { picked = it }
        }
    }
}
