package me.amitportfolio.readmoney.ui.payments

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import me.amitportfolio.readmoney.R
import me.amitportfolio.readmoney.Session
import me.amitportfolio.readmoney.core.AccountType
import me.amitportfolio.readmoney.core.CategoryKind
import me.amitportfolio.readmoney.core.PaidWith
import me.amitportfolio.readmoney.core.PaymentType
import me.amitportfolio.readmoney.core.TypedAmount
import me.amitportfolio.readmoney.core.dayName
import me.amitportfolio.readmoney.core.rupees
import me.amitportfolio.readmoney.core.timeName
import me.amitportfolio.readmoney.data.Account
import me.amitportfolio.readmoney.data.CASH
import me.amitportfolio.readmoney.data.Category
import me.amitportfolio.readmoney.data.Choices
import me.amitportfolio.readmoney.data.Draft
import me.amitportfolio.readmoney.data.UNCATEGORISED
import me.amitportfolio.readmoney.ui.LocalNavigator
import me.amitportfolio.readmoney.ui.LocalSession
import me.amitportfolio.readmoney.ui.Screen
import me.amitportfolio.readmoney.ui.components.BottomButton
import me.amitportfolio.readmoney.ui.components.Chip
import me.amitportfolio.readmoney.ui.components.ConfirmDialog
import me.amitportfolio.readmoney.ui.components.InnerScreen
import me.amitportfolio.readmoney.ui.components.Keypad
import me.amitportfolio.readmoney.ui.components.ListItem
import me.amitportfolio.readmoney.ui.components.LocalMessages
import me.amitportfolio.readmoney.ui.components.Panel
import me.amitportfolio.readmoney.ui.components.Rule
import me.amitportfolio.readmoney.ui.components.Segments
import me.amitportfolio.readmoney.ui.components.Words
import me.amitportfolio.readmoney.ui.screenModel
import me.amitportfolio.readmoney.ui.theme.Type
import me.amitportfolio.readmoney.ui.theme.colours
import java.time.LocalDateTime

data class Form(
    val draft: Draft,
    val amount: TypedAmount,
    /** True until you change it, so the form can say where the choice came from. */
    val accountIsLastUsed: Boolean = false,
    val appIsLastUsed: Boolean = false,
    val amountMissing: Boolean = false,
    val sameAccounts: Boolean = false,
    val saving: Boolean = false,
)

data class FormState(
    val form: Form,
    val isChanged: Boolean,
    val categories: List<Category>,
    val favourites: List<Category>,
    val accounts: List<Account>,
    val choices: Choices
)

class PaymentFormModel(session: Session, private val id: String?) : ViewModel() {
    val repository = session.repository
    private val form = MutableStateFlow<Form?>(null)
    private var start: Form? = null

    private val use = combine(
        repository.categoryUse(PaymentType.EXPENSE, repository.today.minusDays(90)),
        repository.categoryUse(PaymentType.INCOME, repository.today.minusDays(365)),
    ) { spent, received -> spent + received }

    val state = combine(
        form,
        repository.categories(),
        repository.accounts(),
        session.settings.choices,
        use
    ) { form, categories, accounts, choices, use ->
        if (form == null) return@combine null
        val kind =
            if (form.draft.type == PaymentType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
        val fitting =
            categories.filter { it.kind == kind && (!it.isArchived || it.id == form.draft.categoryId) }
        val usual = fitting.filter { it.id != UNCATEGORISED }
            .sortedWith(compareByDescending<Category> { use[it.id] ?: 0 }.thenBy { it.sortOrder })
            .take(4)
        // The chosen one is always in view, even when it is not among the most used.
        val picked = fitting.find { it.id == form.draft.categoryId }
        val changed =
            start.let { it != null && (it.draft != form.draft || it.amount != form.amount) }
        FormState(
            form,
            changed,
            fitting,
            if (picked == null || picked in usual) usual else usual.take(3) + picked,
            accounts,
            choices
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            val existing = id?.let { repository.draft(it) }
            val first = if (existing != null) {
                Form(existing, TypedAmount.of(existing.amountMinor))
            } else {
                val last = repository.lastAccountUsed(PaymentType.EXPENSE)
                val from = last ?: CASH
                val draft = Draft(
                    accountId = from,
                    paidWith = repository.lastAppUsed(from) ?: PaidWith.UNKNOWN,
                    occurredAt = repository.clock.instant()
                )
                Form(
                    draft,
                    TypedAmount(""),
                    accountIsLastUsed = last != null,
                    appIsLastUsed = last != null
                )
            }
            start = first
            form.value = first
        }
    }

    fun change(how: (Draft) -> Draft) =
        form.update { it?.copy(draft = how(it.draft), sameAccounts = false) }

    fun type(how: (TypedAmount) -> TypedAmount) =
        form.update { it?.copy(amount = how(it.amount), amountMissing = false) }

    fun setType(type: PaymentType) = change { d ->
        // Income has its own categories, and a move between accounts has none.
        val keeps =
            type != PaymentType.TRANSFER && (d.type == PaymentType.INCOME) == (type == PaymentType.INCOME)
        d.copy(type = type, categoryId = d.categoryId.takeIf { keeps })
    }

    fun setAccount(account: Account?) {
        form.update {
            it?.copy(
                draft = it.draft.copy(accountId = account?.id),
                accountIsLastUsed = false,
                sameAccounts = false
            )
        }
        if (id != null || account == null) return
        viewModelScope.launch {
            val app = repository.lastAppUsed(account.id) ?: PaidWith.UNKNOWN
            form.update { it?.copy(draft = it.draft.copy(paidWith = app), appIsLastUsed = true) }
        }
    }

    fun setApp(app: PaidWith) =
        form.update { it?.copy(draft = it.draft.copy(paidWith = app), appIsLastUsed = false) }

    fun save(onSaved: (id: String, draft: Draft) -> Unit) {
        val f = form.value ?: return
        val draft = f.draft.copy(amountMinor = f.amount.paise)
        if (draft.amountMinor <= 0) {
            form.value = f.copy(amountMissing = true)
            return
        }
        if (draft.type == PaymentType.TRANSFER && (draft.accountId == null || draft.counterAccountId == null || draft.accountId == draft.counterAccountId)) {
            form.value = f.copy(sameAccounts = true)
            return
        }
        form.value = f.copy(saving = true)
        viewModelScope.launch { onSaved(repository.save(draft, id), draft) }
    }
}

private enum class Picker { CATEGORY, ACCOUNT, OTHER_ACCOUNT, APP, WHEN, SHOP }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaymentFormScreen(id: String?) {
    val model = screenModel { PaymentFormModel(it, id) }
    val state by model.state.collectAsStateWithLifecycle()
    val go = LocalNavigator.current
    val messages = LocalMessages.current
    val session = LocalSession.current
    var picker by rememberSaveable { mutableStateOf<Picker?>(null) }
    var typing by rememberSaveable { mutableStateOf(id == null) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    val now = state ?: return
    val form = now.form
    val draft = form.draft
    val zone = model.repository.clock.zone
    BackHandler(now.isChanged) { leaving = true }

    val save = {
        if (form.amount.paise <= 0) typing = true
        model.save { saved, d ->
            go.back()
            if (id == null) messages.show(
                "${rupees(d.amountMinor)} added",
                "Undo"
            ) { session.launch { delete(saved) } } else messages.show("Changes saved")
        }
    }
    InnerScreen(
        if (id == null) "Add payment" else "Edit payment",
        { if (now.isChanged) leaving = true else go.back() },
        closes = true,
        bottom = {
            BottomButton(if (id == null) "Save" else "Save changes", save, busy = form.saving)
            AnimatedVisibility(
                typing,
                enter = expandVertically(tween(250)),
                exit = shrinkVertically(tween(250))
            ) {
                Keypad({ key -> model.type { it.press(key) } }, { model.type { it.erase() } })
            }
        },
    ) {
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Segments(PaymentType.entries, draft.type, { it.label }, model::setType)
            AmountEntry(form, typing) { typing = true }
            if (draft.type != PaymentType.TRANSFER) {
                Words("Category", Type.labelMedium, colours.textSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (c in now.favourites) {
                        Chip(
                            c.name,
                            c.id == draft.categoryId,
                            { model.change { d -> d.copy(categoryId = c.id.takeIf { it != d.categoryId }) } },
                            role = Role.RadioButton
                        )
                    }
                    Chip(
                        "All categories",
                        false,
                        { picker = Picker.CATEGORY },
                        R.drawable.ic_expand
                    )
                }
            }
        }
        Panel {
            val account = now.accounts.find { it.id == draft.accountId }
            ListItem(
                accountIcon(account?.type),
                accountText(account),
                draft.type.accountLabel + if (form.accountIsLastUsed) ". Last one you used" else ""
            ) { picker = Picker.ACCOUNT }
            Rule(56.dp)
            if (draft.type == PaymentType.TRANSFER) {
                val other = now.accounts.find { it.id == draft.counterAccountId }
                ListItem(
                    accountIcon(other?.type),
                    if (other == null) "Choose an account" else accountText(other),
                    "Moved to"
                ) { picker = Picker.OTHER_ACCOUNT }
                Rule(56.dp)
            } else if (account?.type != AccountType.CASH && draft.type != PaymentType.INCOME) {
                val remembered = form.appIsLastUsed && draft.paidWith != PaidWith.UNKNOWN
                ListItem(
                    R.drawable.ic_tap,
                    draft.paidWith.label,
                    if (remembered) "Paid with. Last one you used here" else "Paid with"
                ) { picker = Picker.APP }
                Rule(56.dp)
            }
            val at = LocalDateTime.ofInstant(draft.occurredAt, zone)
            val today = model.repository.today
            val day = if (at.toLocalDate() == today) "Today" else dayName(at.toLocalDate(), today)
            ListItem(
                R.drawable.ic_calendar,
                "$day, ${timeName(at.toLocalTime())}",
                "When"
            ) { picker = Picker.WHEN }
            Rule(56.dp)
            val text = listOf(draft.shop, draft.note).filter { it.isNotBlank() }.joinToString(". ")
            ListItem(
                R.drawable.ic_edit,
                text.ifEmpty { "Add a shop or note" },
                "Shop and note"
            ) { picker = Picker.SHOP }
        }
        if (form.sameAccounts) {
            Words(
                "Choose two different accounts to move money between",
                Type.bodySmall,
                colours.textError,
                Modifier
                    .padding(16.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite })
        }
    }

    val focus = LocalFocusManager.current
    val close = { picker = null; focus.clearFocus() }
    when (picker) {
        Picker.CATEGORY -> CategorySheet(
            "Category",
            now.categories,
            draft.categoryId,
            close,
            { go.open(Screen.CategoryForm(income = draft.type == PaymentType.INCOME)) }) { c ->
            model.change {
                it.copy(
                    categoryId = c.id
                )
            }
        }

        Picker.ACCOUNT -> AccountSheet(
            draft.type.accountLabel,
            now.accounts,
            draft.accountId,
            close,
            model::setAccount
        )

        Picker.OTHER_ACCOUNT -> AccountSheet(
            "Moved to",
            now.accounts,
            draft.counterAccountId,
            close
        ) { a -> model.change { it.copy(counterAccountId = a?.id) } }

        Picker.APP -> AppSheet(draft.paidWith, close, model::setApp)
        Picker.WHEN -> WhenSheet(
            LocalDateTime.ofInstant(draft.occurredAt, zone),
            model.repository.today,
            now.choices.calendar,
            close
        ) { t -> model.change { it.copy(occurredAt = t.atZone(zone).toInstant()) } }

        Picker.SHOP -> ShopAndNoteSheet(
            draft.shop,
            draft.note,
            { model.repository.shopsLike(it) },
            close
        ) { shop, note -> model.change { it.copy(shop = shop, note = note) } }

        null -> {}
    }
    if (leaving) {
        ConfirmDialog(
            if (id == null) "Discard this payment?" else "Discard your changes?",
            "Nothing has been saved yet.",
            "Discard",
            { leaving = false; go.back() },
            { leaving = false })
    }
}

@Composable
private fun AmountEntry(form: Form, typing: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Change the amount", role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Words(
            "Amount",
            Type.labelMedium,
            if (form.amountMissing) colours.textError else colours.textSecondary
        )
        val comesIn = form.draft.type == PaymentType.INCOME || form.draft.type == PaymentType.REFUND
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Words(
                form.amount.shown,
                Type.amountHero,
                if (form.amount.text.isEmpty()) colours.textSecondary else if (comesIn) colours.textIn else colours.textInk
            )
            if (typing) Box(Modifier
                .width(2.dp)
                .height(36.dp)
                .background(colours.ink))
        }
        if (form.amountMissing) Words(
            "Enter an amount above zero",
            Type.bodySmall,
            colours.textError,
            Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}
